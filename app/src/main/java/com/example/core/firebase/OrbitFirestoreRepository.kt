package com.example.core.firebase

import android.content.Context
import com.example.R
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OrbitFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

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
        costDeltaUsd: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val convRef = db.collection("users").document(uid).collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document()
        return try {
            db.runBatch { batch ->
                batch.set(
                    msgRef,
                    mapOf(
                        "userId" to uid,
                        "role" to role,
                        "content" to content.take(50000).ifBlank { "(vacío)" },
                        "modelId" to modelId.take(120),
                        "searchMode" to searchMode,
                        "searchTokensSpent" to searchTokensSpent.coerceIn(0L, 12L),
                        "sourcesJson" to sourcesJson.take(20000),
                        "hasAttachment" to hasAttachment,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    convRef,
                    mapOf(
                        "modelId" to modelId.take(120),
                        "modelName" to modelName.take(120),
                        "provider" to provider,
                        "lastMessagePreview" to content.replace('\n', ' ').take(280),
                        "messageCount" to FieldValue.increment(1L),
                        "totalTokensUsed" to FieldValue.increment(tokensDelta.coerceAtLeast(0L)),
                        "estimatedCostUsd" to FieldValue.increment(costDeltaUsd.coerceAtLeast(0.0)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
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
}
