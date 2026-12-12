package com.example.core.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.smartMemoryDataStore by preferencesDataStore(name = "orbit_smart_memory_store")

enum class MemoryCategory(val label: String) {
    PROFILE("Perfil"),
    PREFERENCE("Preferencia"),
    PROJECT("Proyecto"),
    STYLE("Estilo"),
    GOAL("Objetivo"),
    FACT("Dato");

    companion object {
        fun fromString(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FACT
    }
}

data class SmartMemoryEntry(
    val id: String,
    val content: String,
    val category: MemoryCategory = MemoryCategory.FACT,
    val source: String = "Auto · Chat",
    val importance: Int = 3,
    val pinned: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class SmartMemoryConfig(
    val autoMemoryEnabled: Boolean = true,
    val useMemoryInConversations: Boolean = true,
    val globalPromptEnabled: Boolean = true,
    val globalPrompt: String = "",
    val applyGlobalPromptToSingulus: Boolean = false
)

class SmartMemoryLocalStore(context: Context) {
    private val appContext = context.applicationContext

    private val keyMemories = stringPreferencesKey("smart_memories_json")
    private val keyAutoMemoryEnabled = booleanPreferencesKey("auto_memory_enabled")
    private val keyUseMemoryInConversations = booleanPreferencesKey("use_memory_in_conversations")
    private val keyGlobalPromptEnabled = booleanPreferencesKey("global_prompt_enabled")
    private val keyGlobalPrompt = stringPreferencesKey("global_prompt_text")
    private val keyApplyGlobalPromptToSingulus = booleanPreferencesKey("apply_global_prompt_to_singulus")

    val memoriesFlow: Flow<List<SmartMemoryEntry>> = appContext.smartMemoryDataStore.data.map { prefs ->
        parseMemories(prefs[keyMemories])
            .sortedWith(compareByDescending<SmartMemoryEntry> { it.pinned }.thenByDescending { it.updatedAtMillis })
    }

    val configFlow: Flow<SmartMemoryConfig> = appContext.smartMemoryDataStore.data.map { prefs ->
        SmartMemoryConfig(
            autoMemoryEnabled = prefs[keyAutoMemoryEnabled] ?: true,
            useMemoryInConversations = prefs[keyUseMemoryInConversations] ?: true,
            globalPromptEnabled = prefs[keyGlobalPromptEnabled] ?: true,
            globalPrompt = prefs[keyGlobalPrompt] ?: "",
            applyGlobalPromptToSingulus = prefs[keyApplyGlobalPromptToSingulus] ?: false
        )
    }

    suspend fun getCurrentMemories(): List<SmartMemoryEntry> = memoriesFlow.first()

    suspend fun getCurrentConfig(): SmartMemoryConfig = configFlow.first()

    suspend fun addManualMemory(
        content: String,
        category: MemoryCategory = MemoryCategory.FACT,
        importance: Int = 4
    ): SmartMemoryEntry? {
        val clean = content.trim().take(240)
        if (clean.isBlank()) return null
        val now = System.currentTimeMillis()
        val entry = SmartMemoryEntry(
            id = "smem_${now}_${(100..999).random()}",
            content = clean,
            category = category,
            source = "Manual",
            importance = importance.coerceIn(1, 5),
            pinned = true,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        upsertMemory(entry)
        return entry
    }

    suspend fun upsertMemory(entry: SmartMemoryEntry) {
        appContext.smartMemoryDataStore.edit { prefs ->
            val current = parseMemories(prefs[keyMemories])
            val updated = (listOf(entry) + current.filterNot { it.id == entry.id }).take(120)
            prefs[keyMemories] = JSONArray(updated.map { toJson(it) }).toString()
        }
    }

    suspend fun applyOperations(
        additionsOrUpdates: List<AutoMemoryMutation>
    ): List<SmartMemoryEntry> {
        if (additionsOrUpdates.isEmpty()) return emptyList()
        val changed = mutableListOf<SmartMemoryEntry>()
        appContext.smartMemoryDataStore.edit { prefs ->
            val current = parseMemories(prefs[keyMemories]).toMutableList()
            val now = System.currentTimeMillis()

            for (op in additionsOrUpdates) {
                when (op.action) {
                    AutoMemoryAction.DELETE -> {
                        if (op.targetId.isNotBlank()) {
                            current.removeAll { it.id == op.targetId }
                        }
                    }

                    AutoMemoryAction.UPDATE -> {
                        val clean = op.content.trim().take(220)
                        if (clean.isBlank()) continue
                        val idx = current.indexOfFirst { it.id == op.targetId }
                        if (idx >= 0) {
                            val updated = current[idx].copy(
                                content = clean,
                                category = op.category,
                                importance = op.importance.coerceIn(1, 5),
                                source = op.source,
                                updatedAtMillis = now
                            )
                            current[idx] = updated
                            changed.add(updated)
                        } else {
                            val created = insertOrDeduplicate(current, clean, op.category, op.importance, op.source, now)
                            changed.add(created)
                        }
                    }

                    AutoMemoryAction.ADD -> {
                        val clean = op.content.trim().take(220)
                        if (clean.isBlank()) continue
                        val created = insertOrDeduplicate(current, clean, op.category, op.importance, op.source, now)
                        changed.add(created)
                    }
                }
            }

            val trimmed = current
                .sortedWith(compareByDescending<SmartMemoryEntry> { it.pinned }.thenByDescending { it.updatedAtMillis })
                .take(120)
            prefs[keyMemories] = JSONArray(trimmed.map { toJson(it) }).toString()
        }
        return changed
    }

    private fun insertOrDeduplicate(
        list: MutableList<SmartMemoryEntry>,
        cleanContent: String,
        category: MemoryCategory,
        importance: Int,
        source: String,
        now: Long
    ): SmartMemoryEntry {
        val normNew = cleanContent.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), "").trim()
        val duplicateIndex = list.indexOfFirst { existing ->
            val normOld = existing.content.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s]"), "").trim()
            normOld == normNew || (normNew.length > 18 && (normOld.contains(normNew) || normNew.contains(normOld)))
        }
        return if (duplicateIndex >= 0) {
            val merged = list[duplicateIndex].copy(
                content = cleanContent,
                category = category,
                importance = maxOf(list[duplicateIndex].importance, importance.coerceIn(1, 5)),
                source = source,
                updatedAtMillis = now
            )
            list[duplicateIndex] = merged
            merged
        } else {
            val created = SmartMemoryEntry(
                id = "smem_${now}_${(100..999).random()}",
                content = cleanContent,
                category = category,
                source = source,
                importance = importance.coerceIn(1, 5),
                pinned = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            list.add(0, created)
            created
        }
    }

    suspend fun togglePin(id: String): SmartMemoryEntry? {
        var toggled: SmartMemoryEntry? = null
        appContext.smartMemoryDataStore.edit { prefs ->
            val updated = parseMemories(prefs[keyMemories]).map {
                if (it.id == id) {
                    val next = it.copy(pinned = !it.pinned, updatedAtMillis = System.currentTimeMillis())
                    toggled = next
                    next
                } else it
            }
            prefs[keyMemories] = JSONArray(updated.map { toJson(it) }).toString()
        }
        return toggled
    }

    suspend fun updateMemoryContent(id: String, newContent: String, newCategory: MemoryCategory): SmartMemoryEntry? {
        val clean = newContent.trim().take(240)
        if (clean.isBlank()) return null
        var updatedEntry: SmartMemoryEntry? = null
        appContext.smartMemoryDataStore.edit { prefs ->
            val updated = parseMemories(prefs[keyMemories]).map {
                if (it.id == id) {
                    val next = it.copy(
                        content = clean,
                        category = newCategory,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    updatedEntry = next
                    next
                } else it
            }
            prefs[keyMemories] = JSONArray(updated.map { toJson(it) }).toString()
        }
        return updatedEntry
    }

    suspend fun deleteMemory(id: String) {
        appContext.smartMemoryDataStore.edit { prefs ->
            val updated = parseMemories(prefs[keyMemories]).filterNot { it.id == id }
            prefs[keyMemories] = JSONArray(updated.map { toJson(it) }).toString()
        }
    }

    suspend fun clearAllMemories() {
        appContext.smartMemoryDataStore.edit { prefs ->
            prefs[keyMemories] = "[]"
        }
    }

    suspend fun replaceAllFromCloud(memories: List<SmartMemoryEntry>) {
        val trimmed = memories
            .sortedWith(compareByDescending<SmartMemoryEntry> { it.pinned }.thenByDescending { it.updatedAtMillis })
            .take(120)
        appContext.smartMemoryDataStore.edit { prefs ->
            prefs[keyMemories] = JSONArray(trimmed.map { toJson(it) }).toString()
        }
    }

    suspend fun updateConfig(transform: (SmartMemoryConfig) -> SmartMemoryConfig): SmartMemoryConfig {
        var result = SmartMemoryConfig()
        appContext.smartMemoryDataStore.edit { prefs ->
            val current = SmartMemoryConfig(
                autoMemoryEnabled = prefs[keyAutoMemoryEnabled] ?: true,
                useMemoryInConversations = prefs[keyUseMemoryInConversations] ?: true,
                globalPromptEnabled = prefs[keyGlobalPromptEnabled] ?: true,
                globalPrompt = prefs[keyGlobalPrompt] ?: "",
                applyGlobalPromptToSingulus = prefs[keyApplyGlobalPromptToSingulus] ?: false
            )
            val next = transform(current)
            result = next.copy(globalPrompt = next.globalPrompt.take(4000))
            prefs[keyAutoMemoryEnabled] = result.autoMemoryEnabled
            prefs[keyUseMemoryInConversations] = result.useMemoryInConversations
            prefs[keyGlobalPromptEnabled] = result.globalPromptEnabled
            prefs[keyGlobalPrompt] = result.globalPrompt
            prefs[keyApplyGlobalPromptToSingulus] = result.applyGlobalPromptToSingulus
        }
        return result
    }

    suspend fun replaceConfigFromCloud(config: SmartMemoryConfig) {
        appContext.smartMemoryDataStore.edit { prefs ->
            prefs[keyAutoMemoryEnabled] = config.autoMemoryEnabled
            prefs[keyUseMemoryInConversations] = config.useMemoryInConversations
            prefs[keyGlobalPromptEnabled] = config.globalPromptEnabled
            prefs[keyGlobalPrompt] = config.globalPrompt.take(4000)
            prefs[keyApplyGlobalPromptToSingulus] = config.applyGlobalPromptToSingulus
        }
    }

    private fun parseMemories(raw: String?): List<SmartMemoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val content = o.optString("content").trim()
                if (content.isBlank()) return@mapNotNull null
                SmartMemoryEntry(
                    id = o.optString("id").ifBlank { "smem_$idx" },
                    content = content,
                    category = MemoryCategory.fromString(o.optString("category")),
                    source = o.optString("source", "Auto · Chat"),
                    importance = o.optInt("importance", 3).coerceIn(1, 5),
                    pinned = o.optBoolean("pinned", false),
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun toJson(entry: SmartMemoryEntry): JSONObject = JSONObject().apply {
        put("id", entry.id)
        put("content", entry.content)
        put("category", entry.category.name)
        put("source", entry.source)
        put("importance", entry.importance)
        put("pinned", entry.pinned)
        put("createdAtMillis", entry.createdAtMillis)
        put("updatedAtMillis", entry.updatedAtMillis)
    }
}

enum class AutoMemoryAction {
    ADD,
    UPDATE,
    DELETE
}

data class AutoMemoryMutation(
    val action: AutoMemoryAction,
    val targetId: String = "",
    val content: String = "",
    val category: MemoryCategory = MemoryCategory.FACT,
    val importance: Int = 3,
    val source: String = "Auto · Chat"
)
