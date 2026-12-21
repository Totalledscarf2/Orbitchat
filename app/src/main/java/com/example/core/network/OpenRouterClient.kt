package com.example.core.network

import android.graphics.Bitmap
import android.util.Base64
import com.example.core.ai.DocumentAttachmentHelper
import com.example.core.ai.OrbitDocumentAttachment
import com.example.core.ai.orbitModelIdentityPrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class AiModelDescriptor(
    val id: String,
    val name: String,
    val provider: String,
    val description: String,
    val contextLength: Int,
    val promptPricePerMillion: Double,
    val completionPricePerMillion: Double,
    val supportsVision: Boolean,
    val supportsFiles: Boolean,
    val supportsTools: Boolean,
    val modalityLabel: String
)

data class OpenRouterChatResult(
    val content: String,
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int,
    val estimatedCostUsd: Double,
    val toolSearchExecuted: TavilyExecutionResult? = null,
    val actualModelId: String? = null
)

class OpenRouterClient(
    private val tavilyClient: TavilyClient,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchLiveModels(apiKeyOverride: String? = null): List<AiModelDescriptor> = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder()
            .url("https://openrouter.ai/api/v1/models")
            .get()
        val apiKey = apiKeyOverride ?: SecretsConfig.openRouterApiKey
        if (apiKey.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $apiKey")
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("OpenRouter catálogo HTTP ${response.code}: ${raw.take(200)}")
            }
            val root = JSONObject(raw)
            val data = root.optJSONArray("data") ?: JSONArray()
            val list = ArrayList<AiModelDescriptor>(data.length())
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                if (id.isBlank()) continue
                val name = obj.optString("name", id)
                val desc = obj.optString("description", "").take(400)
                val ctx = obj.optInt("context_length", 8192)
                val pricing = obj.optJSONObject("pricing")
                val promptPerTok = pricing?.optString("prompt", "")?.toDoubleOrNull() ?: -1.0
                val compPerTok = pricing?.optString("completion", "")?.toDoubleOrNull() ?: -1.0
                val arch = obj.optJSONObject("architecture")
                val modality = arch?.optString("modality", "text->text") ?: "text->text"
                val inputModalities = arch?.optJSONArray("input_modalities")
                var hasVision = modality.substringBefore("->").contains("image", ignoreCase = true)
                var hasFiles = modality.substringBefore("->").contains("file", ignoreCase = true)
                if (inputModalities != null) {
                    for (m in 0 until inputModalities.length()) {
                        val mod = inputModalities.optString(m, "")
                        if (mod.equals("image", ignoreCase = true)) hasVision = true
                        if (mod.equals("file", ignoreCase = true)) hasFiles = true
                    }
                }
                val supportedParams = obj.optJSONArray("supported_parameters")
                var supportsTools = false
                if (supportedParams != null) {
                    for (p in 0 until supportedParams.length()) {
                        if (supportedParams.optString(p) == "tools") supportsTools = true
                    }
                }
                list.add(
                    AiModelDescriptor(
                        id = id,
                        name = name,
                        provider = "openrouter",
                        description = desc,
                        contextLength = ctx,
                        promptPricePerMillion = promptPerTok * 1_000_000.0,
                        completionPricePerMillion = compPerTok * 1_000_000.0,
                        supportsVision = hasVision,
                        supportsFiles = hasFiles,
                        supportsTools = supportsTools,
                        modalityLabel = modality
                    )
                )
            }
            list
        }
    }

    suspend fun resolveTextModel(id: String): AiModelDescriptor = fetchLiveModels().firstOrNull {
        it.id == id && it.modalityLabel.substringAfter("->", "").contains("text", true)
    } ?: error("Modelo de texto no disponible: $id")

    suspend fun generateDesignJson(modelId: String, prompt: String, systemPrompt: String, maxTokens: Int = 8192): String {
        val result = chatCompletionWithOptionalTavilyTool(
            model = resolveTextModel(modelId), history = emptyList(), userPrompt = prompt,
            attachedBitmaps = emptyList(), temperature = 0.6, maxTokens = maxTokens,
            allowAutonomousTavilyTool = false, canAffordSearchTokens = { false },
            onToolStatus = {}, systemPrompt = systemPrompt + "\nReturn only a valid JSON object."
        ).content
        val start = result.indexOf('{')
        val end = result.lastIndexOf('}')
        require(start >= 0 && end > start) { "El modelo no devolvió un diseño JSON válido." }
        return JSONObject(result.substring(start, end + 1)).toString()
    }

    suspend fun verifyApiKey(candidateKey: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = candidateKey.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Ingresa una OpenRouter API Key antes de probar."))
        }
        runCatching {
            val req = Request.Builder()
                .url("https://openrouter.ai/api/v1/key")
                .addHeader("Authorization", "Bearer $clean")
                .get()
                .build()
            httpClient.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Clave rechazada por OpenRouter (HTTP ${response.code}).")
                }
                val data = JSONObject(raw).optJSONObject("data")
                val label = data?.optString("label", "")?.takeIf { it.isNotBlank() } ?: "Llave válida"
                "OpenRouter verificado · $label"
            }
        }
    }

    suspend fun chatCompletionWithOptionalTavilyTool(
        model: AiModelDescriptor,
        history: List<Pair<String, String>>,
        userPrompt: String,
        attachedBitmaps: List<Bitmap>,
        attachedDocuments: List<OrbitDocumentAttachment> = emptyList(),
        temperature: Double,
        maxTokens: Int,
        allowAutonomousTavilyTool: Boolean,
        canAffordSearchTokens: (Int) -> Boolean,
        onToolStatus: (String) -> Unit,
        systemPrompt: String? = null,
        onPartial: ((String) -> Unit)? = null,
        onReasoning: ((String) -> Unit)? = null,
        apiKeyOverride: String? = null,
        strictModel: Boolean = false
    ): OpenRouterChatResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyOverride ?: SecretsConfig.openRouterApiKey
        require(!strictModel || !allowAutonomousTavilyTool)
        if (apiKey.isBlank()) {
            throw IllegalStateException("OpenRouter API Key no configurada. Agrégala en el apartado Llaves.")
        }

        val baseSystemPrompt = systemPrompt?.takeIf { it.isNotBlank() }
            ?: ("Eres ORBIT Intelligence. Responde con precisión técnica y claridad. " +
                "Nunca inventes fuentes web; solo cita fuentes que hayas recibido en resultados de búsqueda reales.")
        val resolvedSystemPrompt = orbitModelIdentityPrompt(baseSystemPrompt, model.id, model.name)

        val textDocsBlock = DocumentAttachmentHelper.buildTextDocumentsPromptBlock(attachedDocuments)
        val effectiveUserPrompt = if (textDocsBlock.isNotBlank()) {
            "$textDocsBlock\n\n$userPrompt"
        } else {
            userPrompt
        }
        val pdfDocs = attachedDocuments.filter { it.isPdf && it.pdfBytes != null }.take(2)

        val messages = JSONArray()
        messages.put(
            JSONObject().apply {
                put("role", "system")
                put("content", resolvedSystemPrompt)
            }
        )
        history.takeLast(180).forEach { (role, text) ->
            messages.put(JSONObject().apply {
                put("role", if (role == "assistant") "assistant" else "user")
                put("content", text)
            })
        }

        val includeImages = attachedBitmaps.isNotEmpty() && model.supportsVision
        val includePdfs = pdfDocs.isNotEmpty() && model.supportsFiles
        if (includeImages || includePdfs) {
            val contentParts = JSONArray()
            contentParts.put(JSONObject().apply {
                put("type", "text")
                put("text", effectiveUserPrompt)
            })
            if (includeImages) {
                attachedBitmaps.take(3).forEach { bmp ->
                    val b64 = bitmapToBase64Jpeg(bmp)
                    contentParts.put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                    })
                }
            }
            if (includePdfs) {
                pdfDocs.forEach { doc ->
                    val pdfBytes = doc.pdfBytes ?: return@forEach
                    val b64 = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
                    contentParts.put(JSONObject().apply {
                        put("type", "file")
                        put(
                            "file",
                            JSONObject().apply {
                                put("filename", doc.fileName)
                                put("file_data", "data:application/pdf;base64,$b64")
                            }
                        )
                    })
                }
            }
            messages.put(JSONObject().apply {
                put("role", "user")
                put("content", contentParts)
            })
        } else {
            messages.put(JSONObject().apply {
                put("role", "user")
                put("content", effectiveUserPrompt)
            })
        }

        val includeTool = allowAutonomousTavilyTool &&
            model.supportsTools &&
            SecretsConfig.isTavilyConfigured &&
            canAffordSearchTokens(1)

        val firstResponse = executeCompletionCall(
            apiKey = apiKey,
            modelId = model.id,
            messages = messages,
            temperature = temperature,
            maxTokens = maxTokens,
            includeTavilyTool = includeTool,
            onPartial = if (includeTool) null else onPartial,
            onReasoning = onReasoning,
            strictModel = strictModel
        )

        var actualModelId = firstResponse.actualModelId
        var totalPromptTok = firstResponse.promptTokens
        var totalCompTok = firstResponse.completionTokens
        var searchResult: TavilyExecutionResult? = null

        val assistantMessage = firstResponse.messageObj
        val toolCalls = assistantMessage?.optJSONArray("tool_calls")

        val finalContent = if (toolCalls != null && toolCalls.length() > 0 && includeTool) {
            val firstCall = toolCalls.optJSONObject(0)
            val callId = firstCall?.optString("id", "call_1") ?: "call_1"
            val fn = firstCall?.optJSONObject("function")
            val argsStr = fn?.optString("arguments", "{}") ?: "{}"
            val argsJson = runCatching { JSONObject(argsStr) }.getOrElse { JSONObject() }
            val searchQuery = argsJson.optString("query", userPrompt).ifBlank { userPrompt }

            onToolStatus("El modelo solicitó búsqueda web en Tavily: \"$searchQuery\"...")
            searchResult = tavilyClient.search(searchQuery, TavilySearchMode.AUTO)

            messages.put(assistantMessage)
            val toolResultText = buildString {
                if (searchResult.answerSummary.isNotBlank()) {
                    appendLine("Resumen Tavily: ${searchResult.answerSummary}")
                }
                searchResult.sources.forEachIndexed { index, src ->
                    appendLine("[${index + 1}] ${src.title} (${src.url})")
                    appendLine(src.snippet.take(600))
                }
            }
            messages.put(JSONObject().apply {
                put("role", "tool")
                put("tool_call_id", callId)
                put("content", toolResultText)
            })

            onToolStatus("Sintetizando resultados verificados...")
            val secondResponse = executeCompletionCall(
                apiKey = apiKey,
                modelId = model.id,
                messages = messages,
                temperature = temperature,
                maxTokens = maxTokens,
                includeTavilyTool = false,
                onPartial = onPartial,
                onReasoning = onReasoning
            )
            actualModelId = secondResponse.actualModelId
            totalPromptTok += secondResponse.promptTokens
            totalCompTok += secondResponse.completionTokens
            secondResponse.content
        } else {
            firstResponse.content
        }

        val costUsd = (totalPromptTok / 1_000_000.0) * model.promptPricePerMillion.coerceAtLeast(0.0) +
            (totalCompTok / 1_000_000.0) * model.completionPricePerMillion.coerceAtLeast(0.0)

        OpenRouterChatResult(
            content = finalContent.ifBlank { "El modelo no generó texto." },
            promptTokens = totalPromptTok,
            completionTokens = totalCompTok,
            totalTokens = totalPromptTok + totalCompTok,
            estimatedCostUsd = costUsd,
            toolSearchExecuted = searchResult,
            actualModelId = actualModelId
        )
    }

    private data class RawCompletion(
        val content: String,
        val messageObj: JSONObject?,
        val promptTokens: Int,
        val completionTokens: Int,
        val actualModelId: String?
    )

    private suspend fun executeCompletionCall(
        apiKey: String,
        modelId: String,
        messages: JSONArray,
        temperature: Double,
        maxTokens: Int,
        includeTavilyTool: Boolean,
        onPartial: ((String) -> Unit)? = null,
        onReasoning: ((String) -> Unit)? = null,
        strictModel: Boolean = false
    ): RawCompletion {
        val payload = JSONObject().apply {
            put("model", modelId)
            if (strictModel) put("provider", JSONObject().put("allow_fallbacks", false))
            put("messages", messages)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            if (onPartial != null && !includeTavilyTool) {
                put("stream", true)
                put("stream_options", JSONObject().put("include_usage", true))
            }
            if (includeTavilyTool) {
                put(
                    "tools",
                    JSONArray().put(
                        JSONObject().apply {
                            put("type", "function")
                            put(
                                "function",
                                JSONObject().apply {
                                    put("name", "tavily_search")
                                    put("description", "Busca información externa actualizada en la web mediante Tavily cuando la pregunta requiera datos recientes o verificación factual.")
                                    put(
                                        "parameters",
                                        JSONObject().apply {
                                            put("type", "object")
                                            put(
                                                "properties",
                                                JSONObject().put(
                                                    "query",
                                                    JSONObject().apply {
                                                        put("type", "string")
                                                        put("description", "Consulta de búsqueda web concisa")
                                                    }
                                                )
                                            )
                                            put("required", JSONArray().put("query"))
                                        }
                                    )
                                }
                            )
                        }
                    )
                )
            }
        }.toString()

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", "https://orbit.aistudio.app")
            .addHeader("X-Title", "ORBIT")
            .post(payload.toRequestBody(jsonMedia))
            .build()

        val context = kotlinx.coroutines.currentCoroutineContext()
        val call = httpClient.newCall(request)
        // Cancel the network call when the collecting coroutine is cancelled.
        val cancellation = kotlinx.coroutines.Job(context[kotlinx.coroutines.Job])
        val handler = cancellation.invokeOnCompletion { cause -> if (cause != null) call.cancel() }
        try {
        call.execute().use { response ->
            if (onPartial != null && !includeTavilyTool && response.isSuccessful) {
                val source = response.body?.source() ?: error("OpenRouter no devolvió datos.")
                val content = StringBuilder()
                val reasoning = StringBuilder()
                var actual: String? = null
                var promptTokens = 0
                var completionTokens = 0
                var completed = false
                while (true) {
                    context.ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") { completed = true; break }
                    if (data.isEmpty()) continue
                    val event = JSONObject(data)
                    event.optJSONObject("error")?.let { error(it.optString("message", "Error de OpenRouter")) }
                    actual = event.optString("model", "").takeIf { it.isNotBlank() } ?: actual
                    event.optJSONObject("usage")?.let {
                        promptTokens = it.optInt("prompt_tokens", promptTokens)
                        completionTokens = it.optInt("completion_tokens", completionTokens)
                    }
                    val choice = event.optJSONArray("choices")?.optJSONObject(0)
                    val delta = choice?.optJSONObject("delta")
                    val thought = delta?.optString("reasoning", "")?.takeUnless { it == "null" }.orEmpty()
                    if (thought.isNotEmpty()) { reasoning.append(thought); onReasoning?.invoke(reasoning.toString()) }
                    val fragment = delta?.optString("content", "")?.takeUnless { it == "null" }.orEmpty()
                    if (fragment.isNotEmpty()) { content.append(fragment); onPartial(content.toString()) }
                    if (choice?.optString("finish_reason")?.let { it.isNotBlank() && it != "null" } == true) completed = true
                }
                check(completed) { "La conexión con OpenRouter se interrumpió." }
                return RawCompletion(content.toString(), null, promptTokens, completionTokens, actual)
            }
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("OpenRouter error HTTP ${response.code}: ${raw.take(260)}")
            }
            val json = JSONObject(raw)
            val usage = json.optJSONObject("usage")
            val promptTok = usage?.optInt("prompt_tokens", 0) ?: 0
            val compTok = usage?.optInt("completion_tokens", 0) ?: 0
            val choices = json.optJSONArray("choices")
            val msgObj = choices?.optJSONObject(0)?.optJSONObject("message")
            val content = msgObj?.optString("content", "")?.takeIf { it != "null" } ?: ""
            return RawCompletion(content, msgObj, promptTok, compTok, json.optString("model", "").takeIf { it.isNotBlank() })
        }
        } catch (e: Exception) {
            context.ensureActive()
            throw e
        } finally {
            handler.dispose()
            cancellation.complete()
        }
    }

    suspend fun generatePosterImage(modelId: String, prompt: String, reference: Bitmap?): Bitmap = withContext(Dispatchers.IO) {
        val key = SecretsConfig.openRouterApiKey
        require(key.isNotBlank()) { "Configura tu OpenRouter API Key." }
        val parts = JSONArray().put(JSONObject().put("type", "text").put("text", prompt))
        if (reference != null) parts.put(JSONObject().put("type", "image_url").put("image_url",
            JSONObject().put("url", "data:image/jpeg;base64," + bitmapToBase64Jpeg(reference))))
        val payload = JSONObject().put("model", modelId)
            .put("modalities", JSONArray().put("image").put("text"))
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", parts)))
        val request = Request.Builder().url("https://openrouter.ai/api/v1/chat/completions")
            .addHeader("Authorization", "Bearer $key").post(payload.toString().toRequestBody(jsonMedia)).build()
        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            check(response.isSuccessful) { "OpenRouter imagen HTTP ${response.code}: ${raw.take(200)}" }
            val url = JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?.optJSONArray("images")?.optJSONObject(0)?.optJSONObject("image_url")?.optString("url").orEmpty()
            require(url.startsWith("data:image/") && url.contains(";base64,")) { "OpenRouter no devolvió una imagen compatible." }
            val bytes = Base64.decode(url.substringAfter(","), Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("Imagen inválida.")
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val scale = minOf(800f / bitmap.width, 800f / bitmap.height, 1f)
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
