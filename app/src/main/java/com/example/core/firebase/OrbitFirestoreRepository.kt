package com.example.core.firebase

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import com.google.firebase.firestore.MetadataChanges
import com.example.core.local.codeStudioHash
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OrbitFirestoreRepository private constructor(
    private val appContext: Context?,
    private val explicitDb: FirebaseFirestore?,
    private val explicitAuth: FirebaseAuth?
) {
    constructor(db: FirebaseFirestore, auth: FirebaseAuth = Firebase.auth) : this(null, db, auth)

    constructor(context: Context) : this(context.applicationContext, null, null)

    private val db: FirebaseFirestore
        get() = explicitDb ?: run {
            val ctx = appContext ?: throw IllegalStateException("Context no disponible para Firestore.")
            OrbitFirebaseBootstrap.ensureInitialized(ctx)
            if (!OrbitFirebaseBootstrap.isFirebaseInitialized(ctx)) {
                throw IllegalStateException("Firebase no está configurado todavía. Añade tus credenciales en Llaves.")
            }
            FirebaseFirestore.getInstance(OrbitFirebaseBootstrap.resolveFirestoreDatabaseId(ctx))
        }

    private val auth: FirebaseAuth
        get() = explicitAuth ?: run {
            val ctx = appContext
            if (ctx != null) OrbitFirebaseBootstrap.ensureInitialized(ctx)
            if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
                throw IllegalStateException("Firebase Auth no está configurado todavía. Añade tus credenciales en Llaves.")
            }
            Firebase.auth
        }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuario debe iniciar sesión con Google antes de acceder a Firestore.")
    }

    private fun <T> Flow<T>.handleFirestoreStreamError(uid: String, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
            }
            throw error
        }

    // --- USER PROFILE & TOKEN WALLET ---
    suspend fun ensureUserProfile(displayName: String?, email: String?): Result<OrbitUserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(OrbitUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val safeName = (displayName?.takeIf { it.isNotBlank() } ?: "Explorador ORBIT").take(60)
            val handleBase = (email?.substringBefore("@")?.replace(Regex("[^a-zA-Z0-9_]"), "") ?: "orbit")
                .take(30).ifBlank { "orbit" }
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "orbitHandle" to "@$handleBase",
                "activeAestheticId" to "frutiger_aero",
                "searchTokensRemaining" to 60L,
                "totalSearchesUsed" to 0L,
                "preferredModelId" to "gemini-4-hydrogen",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(
                OrbitUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: OrbitUserProfile(id = uid, userId = uid, displayName = safeName, orbitHandle = "@$handleBase")
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<OrbitUserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(OrbitUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun updateActiveAesthetic(aestheticId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "activeAestheticId" to aestheticId.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredModel(modelId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredModelId" to modelId.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordTavilySearchCharge(
        query: String,
        mode: String,
        tokensToDeduct: Long,
        resultCount: Long,
        succeeded: Boolean
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val userRef = db.collection("users").document(uid)
        val logRef = userRef.collection("search_logs").document()
        return try {
            val remaining = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentTokens = snap.getLong("searchTokensRemaining") ?: 0L
                val totalUsed = snap.getLong("totalSearchesUsed") ?: 0L
                val actualCharge = if (succeeded) tokensToDeduct.coerceIn(1L, 12L) else 0L
                if (actualCharge > 0L && currentTokens < actualCharge) {
                    throw IllegalStateException("Tokens de búsqueda insuficientes ($currentTokens disponibles, se requieren $actualCharge).")
                }
                val newRemaining = (currentTokens - actualCharge).coerceAtLeast(0L)
                if (actualCharge > 0L) {
                    tx.update(
                        userRef,
                        mapOf(
                            "searchTokensRemaining" to newRemaining,
                            "totalSearchesUsed" to totalUsed + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    logRef,
                    mapOf(
                        "userId" to uid,
                        "query" to query.take(500).ifBlank { "search" },
                        "mode" to mode,
                        "tokensCharged" to actualCharge,
                        "status" to if (succeeded) "completed" else "failed_no_charge",
                        "resultCount" to resultCount.coerceIn(0L, 50L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                newRemaining
            }.await()
            Result.success(remaining)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/search_logs")
            Result.failure(e)
        }
    }

    fun observeSearchLogs(uid: String): Flow<List<SearchTokenLog>> = flow {
        val path = "users/$uid/search_logs"
        emitAll(
            db.collection("users").document(uid).collection("search_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { it.toObjects(SearchTokenLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    // --- INTELLIGENCE CONVERSATIONS & MESSAGES ---
    fun observeConversations(uid: String): Flow<List<IntelligenceConversation>> = flow {
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IntelligenceConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.pinned }
                }
                .handleFirestoreStreamError(uid, path)
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<IntelligenceMessage>> = flow {
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(IntelligenceMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun createConversation(
        title: String,
        modelId: String,
        modelName: String,
        provider: String,
        temperature: Double,
        maxTokens: Long
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val col = db.collection("users").document(uid).collection("conversations")
        val docRef = col.document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "title" to title.take(120).ifBlank { "Nueva sesión" },
                "modelId" to modelId.take(120),
                "modelName" to modelName.take(120),
                "provider" to provider,
                "temperature" to temperature.coerceIn(0.0, 2.0),
                "maxTokens" to maxTokens.coerceIn(64L, 32768L),
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "totalTokensUsed" to 0L,
                "estimatedCostUsd" to 0.0,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun appendMessageAndUpdateConversation(
        conversationId: String,
        role: String,
        content: String,
        modelId: String,
        modelName: String,
        provider: String,
        searchMode: String,
        searchTokensSpent: Long,
        sourcesJson: String,
        hasAttachment: Boolean,
        tokensDelta: Long,
        costDeltaUsd: Double,
        responseModelId: String = modelId,
        replaceAssistantId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document()
        return try {
            val message = mapOf(
                        "userId" to uid,
                        "role" to role,
                        "content" to content.take(50000).ifBlank { "(vacío)" },
                        "modelId" to responseModelId.take(120),
                        "usageTokens" to tokensDelta.coerceAtLeast(0L),
                        "usageCostUsd" to costDeltaUsd.coerceAtLeast(0.0),
                        "searchMode" to searchMode,
                        "searchTokensSpent" to searchTokensSpent.coerceIn(0L, 12L),
                        "sourcesJson" to sourcesJson.take(20000),
                        "hasAttachment" to hasAttachment,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
            )
            val updates = mapOf(
                        "modelId" to modelId.take(120),
                        "modelName" to modelName.take(120),
                        "provider" to provider,
                        "lastMessagePreview" to content.replace('\n', ' ').take(280),
                        "messageCount" to FieldValue.increment(if (replaceAssistantId == null) 1L else 0L),
                        "totalTokensUsed" to FieldValue.increment(tokensDelta.coerceAtLeast(0L)),
                        "estimatedCostUsd" to FieldValue.increment(costDeltaUsd.coerceAtLeast(0.0)),
                        "updatedAt" to FieldValue.serverTimestamp()
            )
            if (replaceAssistantId == null) {
                db.runBatch { batch ->
                    batch.set(msgRef, message)
                    batch.update(convRef, updates)
                }.await()
            } else {
                check(role == "assistant")
                val previousRef = convRef.collection("messages").document(replaceAssistantId)
                db.runTransaction { transaction ->
                    check(transaction.get(previousRef).getString("role") == "assistant") {
                        "La respuesta original ya no está disponible."
                    }
                    transaction.set(msgRef, message)
                    transaction.delete(previousRef)
                    transaction.update(convRef, updates)
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationParams(
        conversationId: String,
        modelId: String,
        modelName: String,
        provider: String,
        temperature: Double,
        maxTokens: Long,
        title: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        return try {
            val updates = mutableMapOf<String, Any>(
                "modelId" to modelId.take(120),
                "modelName" to modelName.take(120),
                "provider" to provider,
                "temperature" to temperature.coerceIn(0.0, 2.0),
                "maxTokens" to maxTokens.coerceIn(64L, 32768L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!title.isNullOrBlank()) {
                updates["title"] = title.take(120)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun renameConversationIfUnchanged(conversationId: String, expectedTitle: String, newTitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val clean = newTitle.trim().take(120)
        if (clean.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        return try {
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists() && snapshot.getString("title") == expectedTitle) {
                    transaction.update(docRef, mapOf("title" to clean, "updatedAt" to FieldValue.serverTimestamp()))
                }
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val clean = newTitle.trim().take(120)
        if (clean.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        return try {
            docRef.update(mapOf("title" to clean, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePinConversation(conversationId: String, currentlyPinned: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        return try {
            docRef.update("pinned", !currentlyPinned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
            .collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- ATELIER AESTHETIC PACKAGES ---
    fun observeUserAesthetics(uid: String): Flow<List<AtelierAestheticDoc>> = flow {
        val path = "users/$uid/aesthetics"
        emitAll(
            db.collection("users").document(uid).collection("aesthetics")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(AtelierAestheticDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun saveAestheticPackage(
        aestheticId: String,
        name: String,
        subtitle: String,
        originSummary: String,
        visualPhilosophy: String,
        sourceAttribution: String,
        packagePayloadJson: String,
        installed: Boolean,
        published: Boolean,
        favorite: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = aestheticId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100).ifBlank { "aes_${System.currentTimeMillis()}" }
        val docRef = db.collection("users").document(uid).collection("aesthetics").document(safeId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to name.take(80).ifBlank { "Estética ORBIT" },
                        "subtitle" to subtitle.take(160),
                        "originSummary" to originSummary.take(2000),
                        "visualPhilosophy" to visualPhilosophy.take(2000),
                        "sourceAttribution" to sourceAttribution.take(500),
                        "packagePayloadJson" to packagePayloadJson.take(60000),
                        "installed" to installed,
                        "published" to published,
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name.take(80).ifBlank { "Estética ORBIT" },
                        "subtitle" to subtitle.take(160),
                        "originSummary" to originSummary.take(2000),
                        "visualPhilosophy" to visualPhilosophy.take(2000),
                        "sourceAttribution" to sourceAttribution.take(500),
                        "packagePayloadJson" to packagePayloadJson.take(60000),
                        "installed" to installed,
                        "published" to published,
                        "favorite" to favorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAestheticPackage(aestheticId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("aesthetics").document(aestheticId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SINGULUS IDENTITIES & ISOLATED MEMORIES ---
    fun observeIdentities(uid: String): Flow<List<SingulusIdentity>> = flow {
        val path = "users/$uid/identities"
        emitAll(
            db.collection("users").document(uid).collection("identities")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(SingulusIdentity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun saveIdentity(identity: SingulusIdentity): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val col = db.collection("users").document(uid).collection("identities")
        val docRef = if (identity.id.isNotBlank()) col.document(identity.id) else col.document()
        return try {
            val existing = if (identity.id.isNotBlank()) docRef.get().await() else null
            val traitsClean = identity.traits.take(12).map { it.take(40) }.filter { it.isNotBlank() }
            if (existing != null && existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to identity.name.take(60).ifBlank { "Singulus" },
                        "archetype" to identity.archetype.take(80).ifBlank { "Identidad Artificial" },
                        "bio" to identity.bio.take(1500),
                        "backstory" to identity.backstory.take(3000),
                        "traits" to traitsClean,
                        "temperament" to identity.temperament.take(120),
                        "humorStyle" to identity.humorStyle.take(120),
                        "values" to identity.values.take(500),
                        "interests" to identity.interests.take(500),
                        "communicationStyle" to identity.communicationStyle.take(500),
                        "vocabularyStyle" to identity.vocabularyStyle.take(200),
                        "language" to identity.language.take(40).ifBlank { "Español" },
                        "goals" to identity.goals.take(500),
                        "relationships" to identity.relationships.take(500),
                        "boundaries" to identity.boundaries.take(500),
                        "appearanceDescription" to identity.appearanceDescription.take(1000),
                        "clothingStyle" to identity.clothingStyle.take(300),
                        "hairStyle" to identity.hairStyle.take(300),
                        "facialFeatures" to identity.facialFeatures.take(300),
                        "expression" to identity.expression.take(200),
                        "portraitBase64" to identity.portraitBase64.take(450000),
                        "openRouterModelId" to identity.openRouterModelId.take(180),
                        "favorite" to identity.favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to identity.name.take(60).ifBlank { "Singulus" },
                        "archetype" to identity.archetype.take(80).ifBlank { "Identidad Artificial" },
                        "bio" to identity.bio.take(1500),
                        "backstory" to identity.backstory.take(3000),
                        "traits" to traitsClean,
                        "temperament" to identity.temperament.take(120),
                        "humorStyle" to identity.humorStyle.take(120),
                        "values" to identity.values.take(500),
                        "interests" to identity.interests.take(500),
                        "communicationStyle" to identity.communicationStyle.take(500),
                        "vocabularyStyle" to identity.vocabularyStyle.take(200),
                        "language" to identity.language.take(40).ifBlank { "Español" },
                        "goals" to identity.goals.take(500),
                        "relationships" to identity.relationships.take(500),
                        "boundaries" to identity.boundaries.take(500),
                        "appearanceDescription" to identity.appearanceDescription.take(1000),
                        "clothingStyle" to identity.clothingStyle.take(300),
                        "hairStyle" to identity.hairStyle.take(300),
                        "facialFeatures" to identity.facialFeatures.take(300),
                        "expression" to identity.expression.take(200),
                        "portraitBase64" to identity.portraitBase64.take(450000),
                        "openRouterModelId" to identity.openRouterModelId.take(180),
                        "favorite" to identity.favorite,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteIdentity(identityId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("identities").document(identityId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeIdentityMemories(uid: String, identityId: String): Flow<List<SingulusMemory>> = flow {
        val path = "users/$uid/identities/$identityId/memories"
        emitAll(
            db.collection("users").document(uid)
                .collection("identities").document(identityId)
                .collection("memories")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(SingulusMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun addIdentityMemory(
        identityId: String,
        kind: String,
        content: String,
        importance: Long = 3L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
            .collection("identities").document(identityId)
            .collection("memories").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "identityId" to identityId,
                    "kind" to kind,
                    "content" to content.take(12000).ifBlank { "(sin contenido)" },
                    "importance" to importance.coerceIn(1L, 5L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateIdentityMemory(
        identityId: String,
        memoryId: String,
        newContent: String,
        importance: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val clean = newContent.trim().take(12000)
        if (clean.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid)
            .collection("identities").document(identityId)
            .collection("memories").document(memoryId)
        return try {
            docRef.update(
                mapOf(
                    "content" to clean,
                    "importance" to importance.coerceIn(1L, 5L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearIdentityChatHistory(identityId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val colRef = db.collection("users").document(uid)
            .collection("identities").document(identityId)
            .collection("memories")
        return try {
            val snap = colRef.whereIn("kind", listOf("chat_user", "chat_persona")).get().await()
            if (!snap.isEmpty) {
                db.runBatch { batch ->
                    snap.documents.forEach { batch.delete(it.reference) }
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteIdentityMemory(identityId: String, memoryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
            .collection("identities").document(identityId)
            .collection("memories").document(memoryId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SHARED ORBIT COLLECTIONS ---
    fun observeCollections(uid: String): Flow<List<OrbitCollectionItem>> = flow {
        val path = "users/$uid/collections"
        emitAll(
            db.collection("users").document(uid).collection("collections")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(OrbitCollectionItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun addToCollection(pillar: String, refId: String, title: String, subtitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("collections").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "pillar" to pillar,
                    "refId" to refId.take(160).ifBlank { "ref" },
                    "title" to title.take(160).ifBlank { "Elemento" },
                    "subtitle" to subtitle.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeFromCollection(itemId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("collections").document(itemId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(rawId: String, fallbackPrefix: String): String =
        rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(100)
            .ifBlank { "${fallbackPrefix}_${System.currentTimeMillis()}" }

    // --- CODE STUDIO APPS ---
    // Legacy documents remain readable and unchanged. Deploy firestore.rules before enabling v2.
    private fun codeLegacyToken(app: com.example.core.local.OrbitCodeApp): String =
        "legacy:" + codeStudioHash(app.toJson().toString())

    private fun legacyCodeApp(doc: DocumentSnapshot): com.example.core.local.OrbitCodeApp? =
        doc.toObject(OrbitCodeAppDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toOrbitCodeApp()

    fun observeLegacyCodeAppSnapshots(uid: String): Flow<CodeCloudSnapshot> = flow {
        emitAll(db.collection("users").document(uid).collection("code_apps").snapshots().map { snapshot ->
            check(auth.currentUser?.uid == uid)
            CodeCloudSnapshot(snapshot.documents.map { doc ->
                val app = checkNotNull(legacyCodeApp(doc)) { "Proyecto antiguo ilegible: ${doc.id}" }
                CodeCloudRecord(app, codeLegacyToken(app))
            }, false)
        })
    }

    fun observeCodeAppSnapshots(uid: String): Flow<CodeCloudSnapshot> = flow {
        val user = db.collection("users").document(uid)
        emitAll(combine(
            user.collection("code_apps").snapshots(MetadataChanges.INCLUDE),
            user.collection("code_apps_v2").snapshots(MetadataChanges.INCLUDE)
        ) { legacy, modern ->
            check(auth.currentUser?.uid == uid) { "La cuenta cambió." }
            val heads = modern.documents.associateBy { it.id }
            val records = mutableListOf<CodeCloudRecord>()
            val tombstones = mutableMapOf<String, String?>()
            var warning: String? = null
            for (doc in legacy.documents) {
                if (doc.id in heads) continue
                val app = checkNotNull(legacyCodeApp(doc)) { "Proyecto remoto antiguo ilegible: ${doc.id}" }
                records.add(CodeCloudRecord(app, codeLegacyToken(app)))
            }
            for (doc in modern.documents) {
                val oldDoc = legacy.documents.firstOrNull { it.id == doc.id }
                val legacyToken = oldDoc?.let { legacyCodeApp(it) }?.let(::codeLegacyToken)
                if (doc.getString("legacyBase") != legacyToken) {
                    warning = "Hay cambios en el formato antiguo de otro dispositivo. Se conservan ambos formatos."
                }
                if (doc.getBoolean("deleted") == true) {
                    tombstones[doc.id] = doc.getString("previousToken")
                    continue
                }
                val hash = checkNotNull(doc.getString("hash"))
                val count = checkNotNull(doc.getLong("count")).toInt()
                val app = CodeStudioCloudStore(doc.reference).download(hash, count)
                records.add(CodeCloudRecord(app, "v2:$hash"))
            }
            CodeCloudSnapshot(records, !legacy.metadata.isFromCache && !modern.metadata.isFromCache &&
                    !legacy.metadata.hasPendingWrites() && !modern.metadata.hasPendingWrites(), tombstones, warning)
        }.handleFirestoreStreamError(uid, "users/$uid/code_apps_v2"))
    }

    fun observeCodeApps(uid: String): Flow<List<com.example.core.local.OrbitCodeApp>> =
        observeCodeAppSnapshots(uid).map { snapshot -> snapshot.records.map { it.app } }

    // Compare the exact remote base before switching the head. Local pending
    // edits remain recoverable on disconnect, permission denial or conflict.
    suspend fun syncCodeApp(
        uid: String,
        app: com.example.core.local.OrbitCodeApp,
        expectedToken: String?,
        deleted: Boolean
    ): Result<String?> {
        return try {
            check(auth.currentUser?.uid == uid) { "La cuenta cambió." }
            require(app.id.matches(Regex("[a-zA-Z0-9_-]{1,128}"))) { "ID de proyecto inválido." }
            val user = db.collection("users").document(uid)
            val legacy = user.collection("code_apps").document(app.id)
            val head = user.collection("code_apps_v2").document(app.id)
            val uploaded = if (deleted) null else CodeStudioCloudStore(head).upload(app)
            val nextToken = uploaded?.let { "v2:${it.first}" }
            db.runTransaction { transaction ->
                val modernDoc = transaction.get(head)
                val legacyDoc = transaction.get(legacy)
                val oldLegacy = if (legacyDoc.exists()) checkNotNull(legacyCodeApp(legacyDoc)) else null
                val legacyToken = oldLegacy?.let(::codeLegacyToken)
                val remoteToken = if (modernDoc.exists()) {
                    if (modernDoc.getBoolean("deleted") == true) "v2:deleted"
                    else "v2:" + checkNotNull(modernDoc.getString("hash"))
                } else legacyToken
                // An older client may have edited the legacy document after migration.
                if (modernDoc.exists() && modernDoc.getString("legacyBase") != legacyToken) {
                    throw IllegalStateException("Conflicto: otra versión de Orbit modificó el formato antiguo. Se conserva la copia local.")
                }
                val same = if (deleted) remoteToken == "v2:deleted" else remoteToken == nextToken
                if (!same) {
                    check(remoteToken == expectedToken) { "Conflicto de sincronización: el proyecto remoto cambió. Se conserva la copia local." }
                    transaction.set(head, mapOf(
                        "userId" to uid,
                        "hash" to (uploaded?.first ?: ""),
                        "count" to (uploaded?.second ?: 0),
                        "deleted" to deleted,
                        "legacyBase" to legacyToken,
                        "previousToken" to remoteToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                }
                Unit
            }.await()
            Result.success(nextToken)
        } catch (e: CancellationException) { throw e }
          catch (e: Exception) { Result.failure(e) }
    }

    // --- SMART MEMORIES & GLOBAL PROMPT CONFIG ---
    fun observeSmartMemories(uid: String): Flow<List<com.example.core.local.SmartMemoryEntry>> = flow {
        val path = "users/$uid/smart_memories"
        emitAll(
            db.collection("users").document(uid).collection("smart_memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SmartMemoryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { it.toSmartMemoryEntry() }
                        .sortedWith(
                            compareByDescending<com.example.core.local.SmartMemoryEntry> { it.pinned }
                                .thenByDescending { it.updatedAtMillis }
                        )
                }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun saveSmartMemory(entry: com.example.core.local.SmartMemoryEntry): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(entry.id, "smem")
        val docRef = db.collection("users").document(uid).collection("smart_memories").document(safeId)
        return try {
            val cleanContent = entry.content.trim().take(400).ifBlank { "Memoria" }
            val cleanCategory = entry.category.name
            val cleanSource = entry.source.take(80)
            val cleanImportance = entry.importance.toLong().coerceIn(1L, 5L)
            val createdMillis = entry.createdAtMillis.coerceAtLeast(0L)
            val updatedMillis = entry.updatedAtMillis.coerceAtLeast(0L)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "content" to cleanContent,
                        "category" to cleanCategory,
                        "source" to cleanSource,
                        "importance" to cleanImportance,
                        "pinned" to entry.pinned,
                        "updatedAtMillis" to updatedMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "content" to cleanContent,
                        "category" to cleanCategory,
                        "source" to cleanSource,
                        "importance" to cleanImportance,
                        "pinned" to entry.pinned,
                        "createdAtMillis" to createdMillis,
                        "updatedAtMillis" to updatedMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSmartMemory(memoryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(memoryId, "smem")
        val docRef = db.collection("users").document(uid).collection("smart_memories").document(safeId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearAllSmartMemories(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val colRef = db.collection("users").document(uid).collection("smart_memories")
        return try {
            val snap = colRef.get().await()
            if (!snap.isEmpty) {
                snap.documents.chunked(400).forEach { chunk ->
                    db.runBatch { batch ->
                        chunk.forEach { batch.delete(it.reference) }
                    }.await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colRef.path)
            Result.failure(e)
        }
    }

    fun observeSmartMemoryConfig(uid: String): Flow<com.example.core.local.SmartMemoryConfig?> = flow {
        val path = "users/$uid/preferences/smart_memory_config"
        emitAll(
            db.collection("users").document(uid)
                .collection("preferences").document("smart_memory_config")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(SmartMemoryConfigDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toSmartMemoryConfig()
                }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun saveSmartMemoryConfig(config: com.example.core.local.SmartMemoryConfig): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
            .collection("preferences").document("smart_memory_config")
        return try {
            val cleanPrompt = config.globalPrompt.take(4000)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "autoMemoryEnabled" to config.autoMemoryEnabled,
                        "useMemoryInConversations" to config.useMemoryInConversations,
                        "globalPromptEnabled" to config.globalPromptEnabled,
                        "globalPrompt" to cleanPrompt,
                        "applyGlobalPromptToSingulus" to config.applyGlobalPromptToSingulus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "autoMemoryEnabled" to config.autoMemoryEnabled,
                        "useMemoryInConversations" to config.useMemoryInConversations,
                        "globalPromptEnabled" to config.globalPromptEnabled,
                        "globalPrompt" to cleanPrompt,
                        "applyGlobalPromptToSingulus" to config.applyGlobalPromptToSingulus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- CUSTOMIZATION / ESTILO CLOUD SYNC ---
    fun observeCustomizationState(uid: String): Flow<CustomizationStateDoc?> = flow {
        val path = "users/$uid/preferences/customization_state"
        emitAll(
            db.collection("users").document(uid)
                .collection("preferences").document("customization_state")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CustomizationStateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun saveCustomizationState(profile: com.example.customization.OrbitThemeProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
            .collection("preferences").document("customization_state")
        return try {
            val activeId = profile.id.take(100).ifBlank { "active" }
            val activeJson = profile.toJsonString().take(200_000)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "activeProfileId" to activeId,
                        "activeProfileJson" to activeJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "activeProfileId" to activeId,
                        "activeProfileJson" to activeJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeStyleProfiles(uid: String): Flow<List<StyleProfileDoc>> = flow {
        val path = "users/$uid/style_profiles"
        emitAll(
            db.collection("users").document(uid).collection("style_profiles")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(StyleProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun saveStyleProfile(profile: com.example.customization.OrbitThemeProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(profile.id, "style")
        val docRef = db.collection("users").document(uid).collection("style_profiles").document(safeId)
        return try {
            val cleanName = profile.name.take(100).ifBlank { "Estilo ORBIT" }
            val cleanDesc = profile.description.take(300)
            val payloadJson = profile.toJsonString().take(200_000)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "profilePayloadJson" to payloadJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "profilePayloadJson" to payloadJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStyleProfile(profileId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(profileId, "style")
        val docRef = db.collection("users").document(uid).collection("style_profiles").document(safeId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- ATELIER POSTERS STUDIO CLOUD SYNC ---
    fun observePosters(uid: String): Flow<List<com.example.posters.PosterProject>> = flow {
        val path = "users/$uid/posters"
        emitAll(
            db.collection("users").document(uid).collection("posters")
                .orderBy("updatedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PosterDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { it.toPosterProject() }
                }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun savePoster(
        project: com.example.posters.PosterProject,
        previewThumbBase64: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(project.id, "poster")
        val docRef = db.collection("users").document(uid).collection("posters").document(safeId)
        return try {
            val cleanTitle = project.title.take(140).ifBlank { "Nuevo Póster" }
            val cleanCollectionId = if (project.collectionId.isBlank()) "" else sanitizeDocId(project.collectionId, "pcol")
            val activeRev = project.activeRevision ?: project.revisions.lastOrNull()
            val activeRevId = (activeRev?.id ?: project.activeRevisionId).take(128).ifBlank { "rev_1" }
            val creativeMode = (activeRev?.brief?.creativeMode?.name ?: "CULTURAL")
            val aestheticSummary = (activeRev?.brief?.aestheticBindings?.joinToString(" + ") { it.aestheticName } ?: "Atelier")
                .take(200)

            var serializedRevs = org.json.JSONArray(project.revisions.takeLast(12).map { it.toJsonObject() }).toString()
            if (serializedRevs.length > 440_000) {
                serializedRevs = org.json.JSONArray(project.revisions.takeLast(4).map { it.toJsonObject() }).toString()
            }
            if (serializedRevs.length > 440_000) {
                serializedRevs = activeRev?.let { org.json.JSONArray(listOf(it.toJsonObject())).toString() } ?: "[]"
            }
            val safeThumb = previewThumbBase64.take(240_000)
            val createdMillis = project.createdAtMillis.coerceAtLeast(0L)
            val updatedMillis = project.updatedAtMillis.coerceAtLeast(createdMillis)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "collectionId" to cleanCollectionId,
                        "favorite" to project.favorite,
                        "activeRevisionId" to activeRevId,
                        "creativeMode" to creativeMode,
                        "aestheticSummary" to aestheticSummary,
                        "revisionsJson" to serializedRevs,
                        "previewThumbBase64" to safeThumb,
                        "createdAtMillis" to createdMillis,
                        "updatedAtMillis" to updatedMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "collectionId" to cleanCollectionId,
                        "favorite" to project.favorite,
                        "activeRevisionId" to activeRevId,
                        "creativeMode" to creativeMode,
                        "aestheticSummary" to aestheticSummary,
                        "revisionsJson" to serializedRevs,
                        "previewThumbBase64" to safeThumb,
                        "createdAtMillis" to createdMillis,
                        "updatedAtMillis" to updatedMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePoster(posterId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(posterId, "poster")
        val docRef = db.collection("users").document(uid).collection("posters").document(safeId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observePosterCollections(uid: String): Flow<List<com.example.posters.PosterCollection>> = flow {
        val path = "users/$uid/poster_collections"
        emitAll(
            db.collection("users").document(uid).collection("poster_collections")
                .orderBy("updatedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PosterCollectionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { it.toPosterCollection() }
                }
                .handleFirestoreStreamError(uid, path)
        )
    }

    suspend fun savePosterCollection(collection: com.example.posters.PosterCollection): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(collection.id, "pcol")
        val docRef = db.collection("users").document(uid).collection("poster_collections").document(safeId)
        return try {
            val cleanName = collection.name.take(80).ifBlank { "Colección" }
            val cleanDesc = collection.description.take(300)
            val cleanHex = collection.accentHex.take(16).ifBlank { "#0084E8" }
            val createdMillis = collection.createdAtMillis.coerceAtLeast(0L)
            val updatedMillis = collection.updatedAtMillis.coerceAtLeast(createdMillis)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "accentHex" to cleanHex,
                        "createdAtMillis" to createdMillis,
                        "updatedAtMillis" to updatedMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "accentHex" to cleanHex,
                        "createdAtMillis" to createdMillis,
                        "updatedAtMillis" to updatedMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePosterCollection(collectionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeId = sanitizeDocId(collectionId, "pcol")
        val docRef = db.collection("users").document(uid).collection("poster_collections").document(safeId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
    suspend fun submitAtelierGallery(id: String, payload: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(id.matches(Regex("[a-zA-Z0-9_-]{1,100}")) && payload.length <= 90000)
        db.collection("atelier_gallery").document(id).set(mapOf(
            "owner" to uid, "status" to "pending", "payload" to payload,
            "createdAt" to FieldValue.serverTimestamp()
        )).await()
        Unit
    }

    suspend fun fetchAtelierGallery(): Result<List<AtelierGalleryEntry>> = runCatching {
        requireUserId()
        db.collection("atelier_gallery").whereEqualTo("status", "approved").limit(100).get().await()
            .documents.mapNotNull { doc ->
                doc.getString("payload")?.let { AtelierGalleryEntry(doc.id, it) }
            }
    }

    suspend fun rateAtelierGallery(id: String, stars: Int): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(stars in 1..5 && id.matches(Regex("[a-zA-Z0-9_-]{1,100}")))
        db.collection("atelier_gallery").document(id).collection("ratings").document(uid)
            .set(mapOf("stars" to stars)).await()
        Unit
    }
}

private fun OrbitCodeAppDoc.toOrbitCodeApp(): com.example.core.local.OrbitCodeApp? {
    if (id.isBlank() || htmlCode.isBlank()) return null
    val arr = org.json.JSONArray(versionsJson)
    val parsedVersions = (0 until arr.length()).map { idx ->
        checkNotNull(com.example.core.local.OrbitCodeAppVersion.fromJson(arr.getJSONObject(idx))) { "Revisión antigua ilegible: $id" }
    }
    val fallbackCreated = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val fallbackUpdated = updatedAt?.toDate()?.time ?: fallbackCreated
    return com.example.core.local.OrbitCodeApp(
        id = id,
        title = title.ifBlank { "App sin título" },
        description = description,
        htmlCode = htmlCode,
        modelId = modelId.ifBlank { "gemini-4-hydrogen" },
        modelName = modelName.ifBlank { "Gemini 4 Hydrogen" },
        aestheticName = aestheticName.ifBlank { "ORBIT" },
        createdAtMillis = if (createdAtMillis > 0L) createdAtMillis else fallbackCreated,
        updatedAtMillis = if (updatedAtMillis > 0L) updatedAtMillis else fallbackUpdated,
        versions = parsedVersions
    )
}

private fun SmartMemoryDoc.toSmartMemoryEntry(): com.example.core.local.SmartMemoryEntry? {
    if (id.isBlank() || content.isBlank()) return null
    val fallbackCreated = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val fallbackUpdated = updatedAt?.toDate()?.time ?: fallbackCreated
    return com.example.core.local.SmartMemoryEntry(
        id = id,
        content = content,
        category = com.example.core.local.MemoryCategory.fromString(category),
        source = source.ifBlank { "Auto · Chat" },
        importance = importance.toInt().coerceIn(1, 5),
        pinned = pinned,
        createdAtMillis = if (createdAtMillis > 0L) createdAtMillis else fallbackCreated,
        updatedAtMillis = if (updatedAtMillis > 0L) updatedAtMillis else fallbackUpdated
    )
}

private fun SmartMemoryConfigDoc.toSmartMemoryConfig(): com.example.core.local.SmartMemoryConfig =
    com.example.core.local.SmartMemoryConfig(
        autoMemoryEnabled = autoMemoryEnabled,
        useMemoryInConversations = useMemoryInConversations,
        globalPromptEnabled = globalPromptEnabled,
        globalPrompt = globalPrompt,
        applyGlobalPromptToSingulus = applyGlobalPromptToSingulus
    )

private fun PosterDoc.toPosterProject(): com.example.posters.PosterProject? {
    if (id.isBlank()) return null
    val revs = runCatching {
        val arr = org.json.JSONArray(revisionsJson)
        (0 until arr.length()).mapNotNull { idx ->
            com.example.posters.PosterRevision.fromJsonObject(arr.optJSONObject(idx))
        }
    }.getOrDefault(emptyList())
    val fallbackCreated = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val fallbackUpdated = updatedAt?.toDate()?.time ?: fallbackCreated
    return com.example.posters.PosterProject(
        id = id,
        title = title.ifBlank { "Nuevo Póster" },
        collectionId = collectionId,
        favorite = favorite,
        activeRevisionId = activeRevisionId.ifBlank { revs.lastOrNull()?.id.orEmpty() },
        revisions = revs,
        createdAtMillis = if (createdAtMillis > 0L) createdAtMillis else fallbackCreated,
        updatedAtMillis = if (updatedAtMillis > 0L) updatedAtMillis else fallbackUpdated
    )
}

private fun PosterCollectionDoc.toPosterCollection(): com.example.posters.PosterCollection? {
    if (id.isBlank() || name.isBlank()) return null
    val fallbackCreated = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val fallbackUpdated = updatedAt?.toDate()?.time ?: fallbackCreated
    return com.example.posters.PosterCollection(
        id = id,
        name = name,
        description = description,
        accentHex = accentHex.ifBlank { "#0084E8" },
        createdAtMillis = if (createdAtMillis > 0L) createdAtMillis else fallbackCreated,
        updatedAtMillis = if (updatedAtMillis > 0L) updatedAtMillis else fallbackUpdated
    )


}



data class AtelierGalleryEntry(val id: String, val payload: String)
