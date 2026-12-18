package com.example.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class TavilySearchMode(
    val command: String,
    val firestoreMode: String,
    val baseCostTokens: Int,
    val maxCostTokens: Int,
    val label: String
) {
    BUSCA("@busca", "busca", 1, 1, "Búsqueda rápida"),
    EXHAUSTIVO("@exhaustivo", "exhaustivo", 3, 3, "Búsqueda exhaustiva"),
    INVESTIGACION("@investigación", "investigacion", 4, 12, "Investigación profunda"),
    AUTO("auto", "auto", 1, 3, "Búsqueda autónoma del modelo");
}

data class TavilySource(
    val title: String,
    val url: String,
    val snippet: String,
    val extractedContent: String = ""
)

data class TavilyExecutionResult(
    val mode: TavilySearchMode,
    val query: String,
    val answerSummary: String,
    val sources: List<TavilySource>,
    val actualTokensConsumed: Int
)

class TavilyClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun search(query: String, mode: TavilySearchMode, apiKeyOverride: String? = null): TavilyExecutionResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyOverride ?: SecretsConfig.tavilyApiKey
        if (apiKey.isBlank()) {
            throw IllegalStateException("Tavily API Key no configurada. Agrégala en el apartado Llaves.")
        }

        val depth = if (mode == TavilySearchMode.BUSCA || mode == TavilySearchMode.AUTO) "basic" else "advanced"
        val maxResults = when (mode) {
            TavilySearchMode.BUSCA -> 5
            TavilySearchMode.AUTO -> 5
            TavilySearchMode.EXHAUSTIVO -> 8
            TavilySearchMode.INVESTIGACION -> 10
        }

        val primarySearch = executeSearchRequest(apiKey, query, depth, maxResults)
        val allSources = primarySearch.sources.toMutableList()
        var tokensUsed = when (mode) {
            TavilySearchMode.BUSCA -> 1
            TavilySearchMode.AUTO -> 1
            TavilySearchMode.EXHAUSTIVO -> 3
            TavilySearchMode.INVESTIGACION -> 4
        }

        if (mode == TavilySearchMode.INVESTIGACION && allSources.isNotEmpty()) {
            // Secondary cross-verification angle (+2 tokens) + content extraction (+2 per URL up to 12 total)
            val secondaryQuery = "$query history context specifications critical analysis"
            val secondary = runCatching { executeSearchRequest(apiKey, secondaryQuery, "advanced", 5) }.getOrNull()
            if (secondary != null) {
                tokensUsed += 2
                val existingUrls = allSources.map { it.url }.toSet()
                secondary.sources.filter { it.url !in existingUrls }.forEach { allSources.add(it) }
            }

            val urlsToExtract = allSources.take(3).map { it.url }
            if (urlsToExtract.isNotEmpty()) {
                val extracted = runCatching { executeExtractRequest(apiKey, urlsToExtract) }.getOrNull()
                if (!extracted.isNullOrEmpty()) {
                    tokensUsed = (tokensUsed + extracted.size * 2).coerceAtMost(12)
                    for (i in allSources.indices) {
                        val content = extracted[allSources[i].url]
                        if (!content.isNullOrBlank()) {
                            allSources[i] = allSources[i].copy(extractedContent = content.take(2500))
                        }
                    }
                }
            }
        }

        TavilyExecutionResult(
            mode = mode,
            query = query,
            answerSummary = primarySearch.answer,
            sources = allSources,
            actualTokensConsumed = tokensUsed.coerceIn(1, mode.maxCostTokens)
        )
    }

    private data class RawSearchResponse(val answer: String, val sources: List<TavilySource>)

    private fun executeSearchRequest(
        apiKey: String,
        query: String,
        searchDepth: String,
        maxResults: Int
    ): RawSearchResponse {
        val body = JSONObject().apply {
            put("api_key", apiKey)
            put("query", query)
            put("search_depth", searchDepth)
            put("include_answer", true)
            put("max_results", maxResults)
        }.toString()

        val request = Request.Builder()
            .url("https://api.tavily.com/search")
            .post(body.toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Tavily error HTTP ${response.code}: ${raw.take(240)}")
            }
            val json = JSONObject(raw)
            val answer = json.optString("answer", "")
            val resultsArr = json.optJSONArray("results") ?: JSONArray()
            val sources = (0 until resultsArr.length()).mapNotNull { idx ->
                val obj = resultsArr.optJSONObject(idx) ?: return@mapNotNull null
                TavilySource(
                    title = obj.optString("title", "Fuente web"),
                    url = obj.optString("url", ""),
                    snippet = obj.optString("content", "")
                )
            }
            return RawSearchResponse(answer, sources)
        }
    }

    private fun executeExtractRequest(apiKey: String, urls: List<String>): Map<String, String> {
        val body = JSONObject().apply {
            put("api_key", apiKey)
            put("urls", JSONArray(urls))
        }.toString()

        val request = Request.Builder()
            .url("https://api.tavily.com/extract")
            .post(body.toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyMap()
            val raw = response.body?.string().orEmpty()
            val json = JSONObject(raw)
            val results = json.optJSONArray("results") ?: return emptyMap()
            val map = mutableMapOf<String, String>()
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val url = item.optString("url", "")
                val rawContent = item.optString("raw_content", "")
                if (url.isNotBlank() && rawContent.isNotBlank()) {
                    map[url] = rawContent
                }
            }
            return map
        }
    }
}
