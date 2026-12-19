package com.example.core.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.atelier.AtelierCollection
import com.example.atelier.AtelierCreativeDraft
import com.example.atelier.AestheticPackage
import com.example.core.firebase.IntelligenceConversation
import com.example.core.firebase.IntelligenceMessage
import com.example.core.firebase.SingulusIdentity
import com.example.core.firebase.SingulusMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private val Context.atelierDataStore by preferencesDataStore(name = "orbit_atelier_local_store")
private val Context.singulusDataStore by preferencesDataStore(name = "orbit_singulus_local_store")
private val Context.intelligenceDataStore by preferencesDataStore(name = "orbit_intelligence_local_store")

class AtelierLocalStore(private val context: Context) {
    private val appContext = context.applicationContext
    private val keySavedPackages = stringPreferencesKey("saved_aesthetics_json")
    private val keyActiveAestheticId = stringPreferencesKey("active_aesthetic_id")

    val savedPackagesFlow: Flow<List<AestheticPackage>> = appContext.atelierDataStore.data.map { prefs ->
        val raw = prefs[keySavedPackages] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                AestheticPackage.fromJsonString(arr.optString(i), "local_custom_$i")
            }
        }.getOrDefault(emptyList())
    }

    val activeAestheticIdFlow: Flow<String> = appContext.atelierDataStore.data.map { prefs ->
        prefs[keyActiveAestheticId]?.takeIf { it.isNotBlank() } ?: "frutiger_aero"
    }

    suspend fun setActiveAestheticId(id: String) {
        appContext.atelierDataStore.edit { prefs ->
            prefs[keyActiveAestheticId] = id
        }
    }

    suspend fun upsertPackage(pkg: AestheticPackage) {
        appContext.atelierDataStore.edit { prefs ->
            val current = parsePackages(prefs[keySavedPackages])
            val updated = listOf(pkg) + current.filterNot { it.id == pkg.id }
            prefs[keySavedPackages] = JSONArray(updated.map { it.toJsonString() }).toString()
        }
    }

    suspend fun deletePackage(id: String) {
        appContext.atelierDataStore.edit { prefs ->
            val current = parsePackages(prefs[keySavedPackages])
            val updated = current.filterNot { it.id == id }
            prefs[keySavedPackages] = JSONArray(updated.map { it.toJsonString() }).toString()
            if (prefs[keyActiveAestheticId] == id) {
                prefs[keyActiveAestheticId] = "frutiger_aero"
            }
        }
    }

    suspend fun persistConceptArtwork(aestheticId: String, bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.filesDir, "atelier_art").apply { mkdirs() }
            val safeName = aestheticId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
            val file = File(dir, "${safeName}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    suspend fun loadAtelierCollection(owner: String?): AtelierCollection =
        AtelierCollection.decode(appContext.atelierDataStore.data.first()[
            stringPreferencesKey("collection_" + (owner ?: "guest"))
        ].orEmpty())

    suspend fun saveAtelierCollection(owner: String?, collection: AtelierCollection) {
        appContext.atelierDataStore.edit {
            it[stringPreferencesKey("collection_" + (owner ?: "guest"))] = collection.encode()
        }
    }

    private fun creativeKey(owner: String?) = stringPreferencesKey(
        "creative_draft_" + (owner ?: "guest")
    )

    suspend fun loadCreativeDraft(owner: String?): AtelierCreativeDraft? =
        appContext.atelierDataStore.data.first()[creativeKey(owner)]?.let { AtelierCreativeDraft.decode(it) }

    suspend fun saveCreativeDraft(owner: String?, draft: AtelierCreativeDraft) {
        appContext.atelierDataStore.edit { it[creativeKey(owner)] = draft.encode() }
    }

    // Downsample before allocating bitmap memory; retain only app-private JPEG references.
    suspend fun importCreativeReference(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            require(bounds.outWidth > 0 && bounds.outHeight > 0)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1280) sample *= 2
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: error("Imagen no compatible")
            val dir = File(appContext.filesDir, "atelier_references").apply { mkdirs() }
            val file = File(dir, "${java.util.UUID.randomUUID()}.jpg")
            try {
                FileOutputStream(file).use { require(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
                Uri.fromFile(file).toString()
            } catch (e: Exception) {
                file.delete()
                throw e
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    private fun creativeReferenceFile(uri: String): File? {
        val path = Uri.parse(uri).path ?: return null
        val file = File(path).canonicalFile
        val directory = File(appContext.filesDir, "atelier_references").canonicalFile
        return file.takeIf { it.parentFile == directory && it.extension == "jpg" }
    }

    suspend fun readCreativeReferences(uris: List<String>): List<Bitmap> = withContext(Dispatchers.IO) {
        uris.take(AtelierCreativeDraft.REFERENCE_LIMIT).mapNotNull { uri ->
            creativeReferenceFile(uri)?.let { BitmapFactory.decodeFile(it.absolutePath) }
        }
    }

    suspend fun deleteCreativeReference(uri: String) = withContext(Dispatchers.IO) {
        creativeReferenceFile(uri)?.delete()
    }

    private fun parsePackages(raw: String?): List<AestheticPackage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                AestheticPackage.fromJsonString(arr.optString(i), "local_custom_$i")
            }
        }.getOrDefault(emptyList())
    }
}

class SingulusLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val keyIdentities = stringPreferencesKey("guest_singulus_identities_json")
    private val keyMemories = stringPreferencesKey("guest_singulus_memories_json")

    val identitiesFlow: Flow<List<SingulusIdentity>> = appContext.singulusDataStore.data.map { prefs ->
        parseIdentities(prefs[keyIdentities])
    }

    val allMemoriesFlow: Flow<List<SingulusMemory>> = appContext.singulusDataStore.data.map { prefs ->
        parseMemories(prefs[keyMemories])
    }

    suspend fun upsertIdentity(identity: SingulusIdentity): String {
        val cleanId = identity.id.ifBlank { "local_id_${System.currentTimeMillis()}" }
        val finalIdObj = identity.copy(id = cleanId, userId = "local_guest")
        appContext.singulusDataStore.edit { prefs ->
            val current = parseIdentities(prefs[keyIdentities])
            val updated = (listOf(finalIdObj) + current.filterNot { it.id == cleanId }).take(40)
            prefs[keyIdentities] = JSONArray(updated.map { identityToJson(it) }).toString()
        }
        return cleanId
    }

    suspend fun deleteIdentity(identityId: String) {
        appContext.singulusDataStore.edit { prefs ->
            val current = parseIdentities(prefs[keyIdentities]).filterNot { it.id == identityId }
            val mems = parseMemories(prefs[keyMemories]).filterNot { it.identityId == identityId }
            prefs[keyIdentities] = JSONArray(current.map { identityToJson(it) }).toString()
            prefs[keyMemories] = JSONArray(mems.map { memoryToJson(it) }).toString()
        }
    }

    suspend fun addMemory(identityId: String, kind: String, content: String, importance: Long): String {
        val memId = "mem_${System.currentTimeMillis()}_${(100..999).random()}"
        val mem = SingulusMemory(
            id = memId,
            userId = "local_guest",
            identityId = identityId,
            kind = kind,
            content = content,
            importance = importance
        )
        appContext.singulusDataStore.edit { prefs ->
            val current = parseMemories(prefs[keyMemories])
            val updated = (current + mem).takeLast(300)
            prefs[keyMemories] = JSONArray(updated.map { memoryToJson(it) }).toString()
        }
        return memId
    }

    suspend fun updateMemoryContent(memoryId: String, newContent: String, importance: Long) {
        val clean = newContent.trim()
        if (clean.isBlank()) return
        appContext.singulusDataStore.edit { prefs ->
            val current = parseMemories(prefs[keyMemories]).map { m ->
                if (m.id == memoryId) m.copy(content = clean, importance = importance.coerceIn(1L, 5L)) else m
            }
            prefs[keyMemories] = JSONArray(current.map { memoryToJson(it) }).toString()
        }
    }

    suspend fun clearChatHistory(identityId: String) {
        appContext.singulusDataStore.edit { prefs ->
            val current = parseMemories(prefs[keyMemories]).filterNot { m ->
                m.identityId == identityId && (m.kind == "chat_user" || m.kind == "chat_persona")
            }
            prefs[keyMemories] = JSONArray(current.map { memoryToJson(it) }).toString()
        }
    }

    suspend fun deleteMemory(memoryId: String) {
        appContext.singulusDataStore.edit { prefs ->
            val current = parseMemories(prefs[keyMemories]).filterNot { it.id == memoryId }
            prefs[keyMemories] = JSONArray(current.map { memoryToJson(it) }).toString()
        }
    }

    private fun parseIdentities(raw: String?): List<SingulusIdentity> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> jsonToIdentity(arr.optJSONObject(i)) }
        }.getOrDefault(emptyList())
    }

    private fun parseMemories(raw: String?): List<SingulusMemory> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> jsonToMemory(arr.optJSONObject(i)) }
        }.getOrDefault(emptyList())
    }

    private fun identityToJson(id: SingulusIdentity): JSONObject = JSONObject().apply {
        put("id", id.id)
        put("name", id.name)
        put("archetype", id.archetype)
        put("bio", id.bio)
        put("backstory", id.backstory)
        put("traits", JSONArray(id.traits))
        put("temperament", id.temperament)
        put("humorStyle", id.humorStyle)
        put("values", id.values)
        put("interests", id.interests)
        put("communicationStyle", id.communicationStyle)
        put("vocabularyStyle", id.vocabularyStyle)
        put("language", id.language)
        put("goals", id.goals)
        put("relationships", id.relationships)
        put("boundaries", id.boundaries)
        put("appearanceDescription", id.appearanceDescription)
        put("clothingStyle", id.clothingStyle)
        put("hairStyle", id.hairStyle)
        put("facialFeatures", id.facialFeatures)
        put("expression", id.expression)
        put("portraitBase64", id.portraitBase64)
        put("openRouterModelId", id.openRouterModelId)
        put("favorite", id.favorite)
    }

    private fun jsonToIdentity(o: JSONObject?): SingulusIdentity? {
        if (o == null) return null
        val tArr = o.optJSONArray("traits")
        val traits = if (tArr != null) (0 until tArr.length()).mapNotNull { tArr.optString(it).takeIf { s -> s.isNotBlank() } } else emptyList()
        return SingulusIdentity(
            id = o.optString("id"),
            userId = "local_guest",
            name = o.optString("name"),
            archetype = o.optString("archetype"),
            bio = o.optString("bio"),
            backstory = o.optString("backstory"),
            traits = traits,
            temperament = o.optString("temperament"),
            humorStyle = o.optString("humorStyle"),
            values = o.optString("values"),
            interests = o.optString("interests"),
            communicationStyle = o.optString("communicationStyle"),
            vocabularyStyle = o.optString("vocabularyStyle"),
            language = o.optString("language", "Español"),
            goals = o.optString("goals"),
            relationships = o.optString("relationships"),
            boundaries = o.optString("boundaries"),
            appearanceDescription = o.optString("appearanceDescription"),
            clothingStyle = o.optString("clothingStyle"),
            hairStyle = o.optString("hairStyle"),
            facialFeatures = o.optString("facialFeatures"),
            expression = o.optString("expression"),
            portraitBase64 = o.optString("portraitBase64"),
            openRouterModelId = o.optString("openRouterModelId"),
            favorite = o.optBoolean("favorite", false)
        )
    }

    private fun memoryToJson(m: SingulusMemory): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("identityId", m.identityId)
        put("kind", m.kind)
        put("content", m.content)
        put("importance", m.importance)
    }

    private fun jsonToMemory(o: JSONObject?): SingulusMemory? {
        if (o == null) return null
        return SingulusMemory(
            id = o.optString("id"),
            userId = "local_guest",
            identityId = o.optString("identityId"),
            kind = o.optString("kind", "memory"),
            content = o.optString("content"),
            importance = o.optLong("importance", 3L)
        )
    }
}

class IntelligenceLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val keyConversations = stringPreferencesKey("guest_intel_conversations_json")
    private val keyMessages = stringPreferencesKey("guest_intel_messages_json")

    val conversationsFlow: Flow<List<IntelligenceConversation>> = appContext.intelligenceDataStore.data.map { prefs ->
        parseConversations(prefs[keyConversations]).sortedByDescending { it.pinned }
    }

    val allMessagesFlow: Flow<List<Pair<String, IntelligenceMessage>>> = appContext.intelligenceDataStore.data.map { prefs ->
        parseMessages(prefs[keyMessages])
    }

    suspend fun createConversation(
        title: String,
        modelId: String,
        modelName: String,
        provider: String,
        temperature: Double,
        maxTokens: Long
    ): String {
        val id = "local_conv_${System.currentTimeMillis()}"
        val conv = IntelligenceConversation(
            id = id,
            userId = "local_guest",
            title = title.take(120).ifBlank { "Sesión local ORBIT" },
            modelId = modelId,
            modelName = modelName,
            provider = provider,
            temperature = temperature,
            maxTokens = maxTokens
        )
        appContext.intelligenceDataStore.edit { prefs ->
            val current = parseConversations(prefs[keyConversations])
            val updated = (listOf(conv) + current).take(30)
            prefs[keyConversations] = JSONArray(updated.map { convToJson(it) }).toString()
        }
        return id
    }

    suspend fun appendMessage(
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
    ) {
        val msg = IntelligenceMessage(
            id = "msg_${System.currentTimeMillis()}_${(100..999).random()}",
            userId = "local_guest",
            role = role,
            content = content,
            modelId = responseModelId,
            usageTokens = tokensDelta,
            usageCostUsd = costDeltaUsd,
            searchMode = searchMode,
            searchTokensSpent = searchTokensSpent,
            sourcesJson = sourcesJson,
            hasAttachment = hasAttachment
        )
        appContext.intelligenceDataStore.edit { prefs ->
            val currentMsgs = parseMessages(prefs[keyMessages])
            val updatedMsgs = if (replaceAssistantId == null) {
                (currentMsgs + (conversationId to msg)).takeLast(400)
            } else {
                val idx = currentMsgs.indexOfFirst { (cid, item) ->
                    cid == conversationId && item.id == replaceAssistantId && item.role == "assistant"
                }
                check(role == "assistant" && idx >= 0) { "La respuesta original ya no está disponible." }
                currentMsgs.toMutableList().apply { this[idx] = conversationId to msg }
            }
            prefs[keyMessages] = JSONArray(updatedMsgs.map { (cid, m) -> msgToJson(cid, m) }).toString()

            val currentConvs = parseConversations(prefs[keyConversations])
            val updatedConvs = currentConvs.map { c ->
                if (c.id == conversationId) {
                    c.copy(
                        modelId = modelId,
                        modelName = modelName,
                        provider = provider,
                        lastMessagePreview = content.take(140),
                        messageCount = c.messageCount + if (replaceAssistantId == null) 1L else 0L,
                        totalTokensUsed = c.totalTokensUsed + tokensDelta,
                        estimatedCostUsd = c.estimatedCostUsd + costDeltaUsd
                    )
                } else c
            }
            prefs[keyConversations] = JSONArray(updatedConvs.map { convToJson(it) }).toString()
        }
    }

    suspend fun updateConversationParams(
        conversationId: String,
        modelId: String,
        modelName: String,
        provider: String,
        temperature: Double,
        maxTokens: Long
    ) {
        appContext.intelligenceDataStore.edit { prefs ->
            val current = parseConversations(prefs[keyConversations])
            val updated = current.map { c ->
                if (c.id == conversationId) {
                    c.copy(
                        modelId = modelId,
                        modelName = modelName,
                        provider = provider,
                        temperature = temperature,
                        maxTokens = maxTokens
                    )
                } else c
            }
            prefs[keyConversations] = JSONArray(updated.map { convToJson(it) }).toString()
        }
    }

    suspend fun renameConversationIfUnchanged(conversationId: String, expectedTitle: String, newTitle: String) {
        val clean = newTitle.trim().take(120)
        if (clean.isBlank()) return
        appContext.intelligenceDataStore.edit { prefs ->
            val updated = parseConversations(prefs[keyConversations]).map { c ->
                if (c.id == conversationId && c.title == expectedTitle) c.copy(title = clean) else c
            }
            prefs[keyConversations] = JSONArray(updated.map { convToJson(it) }).toString()
        }
    }

    suspend fun renameConversation(conversationId: String, newTitle: String) {
        val clean = newTitle.trim().take(120)
        if (clean.isBlank()) return
        appContext.intelligenceDataStore.edit { prefs ->
            val updated = parseConversations(prefs[keyConversations]).map { c ->
                if (c.id == conversationId) c.copy(title = clean) else c
            }
            prefs[keyConversations] = JSONArray(updated.map { convToJson(it) }).toString()
        }
    }

    suspend fun togglePinConversation(conversationId: String) {
        appContext.intelligenceDataStore.edit { prefs ->
            val updated = parseConversations(prefs[keyConversations]).map { c ->
                if (c.id == conversationId) c.copy(pinned = !c.pinned) else c
            }
            prefs[keyConversations] = JSONArray(updated.map { convToJson(it) }).toString()
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String) {
        appContext.intelligenceDataStore.edit { prefs ->
            val updatedMsgs = parseMessages(prefs[keyMessages]).filterNot { (cid, m) ->
                cid == conversationId && m.id == messageId
            }
            prefs[keyMessages] = JSONArray(updatedMsgs.map { (cid, m) -> msgToJson(cid, m) }).toString()
        }
    }

    suspend fun deleteConversation(conversationId: String) {
        appContext.intelligenceDataStore.edit { prefs ->
            val updatedConvs = parseConversations(prefs[keyConversations]).filterNot { it.id == conversationId }
            val updatedMsgs = parseMessages(prefs[keyMessages]).filterNot { it.first == conversationId }
            prefs[keyConversations] = JSONArray(updatedConvs.map { convToJson(it) }).toString()
            prefs[keyMessages] = JSONArray(updatedMsgs.map { (cid, m) -> msgToJson(cid, m) }).toString()
        }
    }

    private fun parseConversations(raw: String?): List<IntelligenceConversation> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                IntelligenceConversation(
                    id = o.optString("id"),
                    userId = "local_guest",
                    title = o.optString("title"),
                    modelId = o.optString("modelId", "gemini-4-hydrogen"),
                    modelName = o.optString("modelName", "Gemini 4 Hydrogen"),
                    provider = o.optString("provider", "firebase_ai"),
                    temperature = o.optDouble("temperature", 0.7),
                    maxTokens = o.optLong("maxTokens", 2048L),
                    lastMessagePreview = o.optString("lastMessagePreview"),
                    messageCount = o.optLong("messageCount", 0L),
                    totalTokensUsed = o.optLong("totalTokensUsed", 0L),
                    estimatedCostUsd = o.optDouble("estimatedCostUsd", 0.0),
                    pinned = o.optBoolean("pinned", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun parseMessages(raw: String?): List<Pair<String, IntelligenceMessage>> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val cid = o.optString("conversationId")
                val m = IntelligenceMessage(
                    id = o.optString("id"),
                    userId = "local_guest",
                    role = o.optString("role", "user"),
                    content = o.optString("content"),
                    modelId = o.optString("modelId"),
                     usageTokens = o.optLong("usageTokens"),
                     usageCostUsd = o.optDouble("usageCostUsd", 0.0),
                    searchMode = o.optString("searchMode", "none"),
                    searchTokensSpent = o.optLong("searchTokensSpent", 0L),
                    sourcesJson = o.optString("sourcesJson", "[]"),
                    hasAttachment = o.optBoolean("hasAttachment", false)
                )
                cid to m
            }
        }.getOrDefault(emptyList())
    }

    private fun convToJson(c: IntelligenceConversation): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("title", c.title)
        put("modelId", c.modelId)
        put("modelName", c.modelName)
        put("provider", c.provider)
        put("temperature", c.temperature)
        put("maxTokens", c.maxTokens)
        put("lastMessagePreview", c.lastMessagePreview)
        put("messageCount", c.messageCount)
        put("totalTokensUsed", c.totalTokensUsed)
        put("estimatedCostUsd", c.estimatedCostUsd)
        put("pinned", c.pinned)
    }

    private fun msgToJson(conversationId: String, m: IntelligenceMessage): JSONObject = JSONObject().apply {
        put("conversationId", conversationId)
        put("id", m.id)
        put("role", m.role)
        put("content", m.content)
        put("modelId", m.modelId)
        put("usageTokens", m.usageTokens)
        put("usageCostUsd", m.usageCostUsd)
        put("searchMode", m.searchMode)
        put("searchTokensSpent", m.searchTokensSpent)
        put("sourcesJson", m.sourcesJson)
        put("hasAttachment", m.hasAttachment)
    }
}


