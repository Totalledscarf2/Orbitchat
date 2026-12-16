package com.example.core.network

import android.graphics.Bitmap
import android.util.Base64
import com.example.core.ai.DocumentAttachmentHelper
import com.example.core.ai.OrbitDocumentAttachment
import kotlinx.coroutines.Dispatchers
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
    val toolSearchExecuted: TavilyExecutionResult? = null
)

class OpenRouterClient(
    private val tavilyClient: TavilyClient,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchLiveModels(): List<AiModelDescriptor> = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder()
            .url("https://openrouter.ai/api/v1/models")
            .get()
        val apiKey = SecretsConfig.openRouterApiKey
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
                val promptPerTok = pricing?.optString("prompt", "0")?.toDoubleOrNull() ?: 0.0
                val compPerTok = pricing?.optString("completion", "0")?.toDoubleOrNull() ?: 0.0
                val arch = obj.optJSONObject("architecture")
                val modality = arch?.optString("modality", "text->text") ?: "text->text"
                val inputModalities = arch?.optJSONArray("input_modalities")
                val inputType = modality.substringBefore("->")
                var hasVision = inputModalities == null && inputType.contains("image", ignoreCase = true)
                var hasFiles = inputModalities == null && inputType.contains("file", ignoreCase = true)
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
        onPartialText: ((String) -> Unit)? = null
    ): OpenRouterChatResult = withContext(Dispatchers.IO) {
        val apiKey = SecretsConfig.openRouterApiKey
        if (apiKey.isBlank()) {
            throw IllegalStateException("OpenRouter API Key no configurada. Agrégala en el apartado Llaves.")
        }

        val resolvedSystemPrompt = systemPrompt?.takeIf { it.isNotBlank() }
            ?: ("Eres ORBIT Intelligence. Responde con precisión técnica y claridad. " +
                "Nunca inventes fuentes web; solo cita fuentes que hayas recibido en resultados de búsqueda reales.")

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
        history.takeLast(14).forEach { (role, text) ->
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
            // Preserve the original tool-call message and provider reasoning details verbatim.
            onPartialText = if (includeTool) null else onPartialText
        )

        var totalPromptTok = firstResponse.promptTokens
        var totalCompTok = firstResponse.completionTokens
        var costUsd = firstResponse.reportedCostUsd ?: estimateCost(firstResponse, model)
        var searchResult: TavilyExecutionResult? = null

        val assistantMessage = firstResponse.message
        val toolCalls = assistantMessage?.optJSONArray("tool_calls")

        val finalContent = if (toolCalls != null && toolCalls.length() > 0 && includeTool) {
            if (toolCalls.length() != 1) {
                throw OpenRouterRequestException("El proveedor devolvió varias búsquedas a la vez. Reintenta sin búsqueda autónoma.")
            }
            val firstCall = toolCalls.optJSONObject(0)
                ?: throw OpenRouterRequestException("OpenRouter devolvió una llamada de búsqueda inválida.")
            val callId = firstCall.optString("id").takeIf { it.isNotBlank() }
                ?: throw OpenRouterRequestException("La búsqueda solicitada no tiene un identificador válido.")
            val fn = firstCall.optJSONObject("function")
            if (fn?.optString("name") != "tavily_search") {
                throw OpenRouterRequestException("El modelo solicitó una herramienta que Orbitchat no admite.")
            }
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
                onPartialText = onPartialText
            )
            totalPromptTok += secondResponse.promptTokens
            totalCompTok += secondResponse.completionTokens
            costUsd += secondResponse.reportedCostUsd ?: estimateCost(secondResponse, model)
            secondResponse.content
        } else {
            if (includeTool && firstResponse.content.isNotBlank()) onPartialText?.invoke(firstResponse.content)
            firstResponse.content
        }

        if (finalContent.isBlank()) {
            throw OpenRouterRequestException("OpenRouter no devolvió texto. Puedes reintentar o cambiar de modelo.")
        }

        OpenRouterChatResult(
            content = finalContent,
            promptTokens = totalPromptTok,
            completionTokens = totalCompTok,
            totalTokens = totalPromptTok + totalCompTok,
            estimatedCostUsd = costUsd,
            toolSearchExecuted = searchResult
        )
    }

    private fun estimateCost(response: OpenRouterCompletion, model: AiModelDescriptor): Double =
        (response.promptTokens / 1_000_000.0) * model.promptPricePerMillion +
            (response.completionTokens / 1_000_000.0) * model.completionPricePerMillion

    private suspend fun executeCompletionCall(
        apiKey: String,
        modelId: String,
        messages: JSONArray,
        temperature: Double,
        maxTokens: Int,
        includeTavilyTool: Boolean,
        onPartialText: ((String) -> Unit)?
    ): OpenRouterCompletion {
        val payload = JSONObject().apply {
            put("model", modelId)
            put("messages", messages)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            if (onPartialText != null) put("stream", true)
            if (includeTavilyTool) {
                put("parallel_tool_calls", false)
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

        return httpClient.awaitOpenRouterResponse(request) { response, isActive ->
            val body = response.body ?: throw OpenRouterRequestException("OpenRouter devolvió una respuesta sin cuerpo.")
            if (!response.isSuccessful) {
                throw OpenRouterWire.httpFailure(response.code, body.string(), response.header("Retry-After"))
            }
            val eventStream = response.header("Content-Type")?.contains("text/event-stream", ignoreCase = true) == true
            if (onPartialText != null && eventStream) {
                val source = body.source()
                OpenRouterWire.parseStream(
                    readLine = { source.readUtf8Line() },
                    onPartial = { text -> if (isActive()) onPartialText(text) }
                )
            } else {
                OpenRouterWire.parseJson(body.string()).also { result ->
                    if (isActive() && result.content.isNotEmpty()) onPartialText?.invoke(result.content)
                }
            }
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
