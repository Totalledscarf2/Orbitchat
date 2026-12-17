package com.example.core.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.codeAppsDataStore by preferencesDataStore(name = "orbit_code_apps_local_store")

data class OrbitCodeAppVersion(
    val versionNumber: Int,
    val prompt: String,
    val summary: String,
    val htmlCode: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val requestedModelId: String? = null,
    val resolvedModelId: String? = null,
    val usageTokens: Long? = null,
    val tokensEstimated: Boolean = false,
    val estimatedCostUsd: Double? = null,
    val elapsedMillis: Long? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("versionNumber", versionNumber)
        put("prompt", prompt)
        put("summary", summary)
        put("htmlCode", htmlCode)
        put("timestampMillis", timestampMillis)
        put("requestedModelId", requestedModelId)
        put("resolvedModelId", resolvedModelId)
        put("usageTokens", usageTokens)
        put("tokensEstimated", tokensEstimated)
        put("estimatedCostUsd", estimatedCostUsd)
        put("elapsedMillis", elapsedMillis)
    }

    companion object {
        fun fromJson(o: JSONObject?): OrbitCodeAppVersion? {
            if (o == null) return null
            val html = o.optString("htmlCode")
            if (html.isBlank()) return null
            return OrbitCodeAppVersion(
                versionNumber = o.optInt("versionNumber", 1).coerceAtLeast(1),
                prompt = o.optString("prompt", ""),
                summary = o.optString("summary", ""),
                htmlCode = html,
                timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                requestedModelId = o.optString("requestedModelId").takeIf { it.isNotBlank() },
                resolvedModelId = o.optString("resolvedModelId").takeIf { it.isNotBlank() },
                usageTokens = if (o.has("usageTokens") && !o.isNull("usageTokens")) o.optLong("usageTokens") else null,
                tokensEstimated = o.optBoolean("tokensEstimated"),
                estimatedCostUsd = if (o.has("estimatedCostUsd") && !o.isNull("estimatedCostUsd")) o.optDouble("estimatedCostUsd").takeIf { it.isFinite() } else null,
                elapsedMillis = if (o.has("elapsedMillis") && !o.isNull("elapsedMillis")) o.optLong("elapsedMillis") else null
            )
        }
    }
}

data class OrbitCodeApp(
    val id: String,
    val title: String,
    val description: String,
    val htmlCode: String,
    val modelId: String,
    val modelName: String,
    val aestheticName: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val versions: List<OrbitCodeAppVersion> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("description", description)
        put("htmlCode", htmlCode)
        put("modelId", modelId)
        put("modelName", modelName)
        put("aestheticName", aestheticName)
        put("createdAtMillis", createdAtMillis)
        put("updatedAtMillis", updatedAtMillis)
        put("versions", JSONArray(versions.map { it.toJson() }))
    }

    companion object {
        fun fromJson(o: JSONObject?): OrbitCodeApp? {
            if (o == null) return null
            val id = o.optString("id")
            val html = o.optString("htmlCode")
            if (id.isBlank() || html.isBlank()) return null
            val vArr = o.optJSONArray("versions")
            val parsedVersions = if (vArr != null) {
                (0 until vArr.length()).mapNotNull { i ->
                    OrbitCodeAppVersion.fromJson(vArr.optJSONObject(i))
                }
            } else emptyList()
            return OrbitCodeApp(
                id = id,
                title = o.optString("title", "App sin título").ifBlank { "App sin título" },
                description = o.optString("description", ""),
                htmlCode = html,
                modelId = o.optString("modelId", "gemini-4-hydrogen"),
                modelName = o.optString("modelName", "Gemini 4 Hydrogen"),
                aestheticName = o.optString("aestheticName", "ORBIT"),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis()),
                versions = parsedVersions
            )
        }
    }
}

class CodeAppsLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val keyAppsJson = stringPreferencesKey("orbit_code_apps_json")

    val appsFlow: Flow<List<OrbitCodeApp>> = appContext.codeAppsDataStore.data.map { prefs ->
        parseApps(prefs[keyAppsJson]).sortedByDescending { it.updatedAtMillis }
    }

    suspend fun upsertApp(app: OrbitCodeApp) {
        appContext.codeAppsDataStore.edit { prefs ->
            val current = parseApps(prefs[keyAppsJson])
            val updated = listOf(app) + current.filterNot { it.id == app.id }
            prefs[keyAppsJson] = JSONArray(updated.map { it.toJson() }).toString()
        }
    }

    suspend fun deleteApp(appId: String) {
        appContext.codeAppsDataStore.edit { prefs ->
            val updated = parseApps(prefs[keyAppsJson]).filterNot { it.id == appId }
            prefs[keyAppsJson] = JSONArray(updated.map { it.toJson() }).toString()
        }
    }

    private fun parseApps(raw: String?): List<OrbitCodeApp> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                OrbitCodeApp.fromJson(arr.optJSONObject(i))
            }
        }.getOrDefault(emptyList())
    }
}
