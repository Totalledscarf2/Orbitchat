package com.example.core.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.core.firebase.OrbitFirebaseBootstrap
import com.example.core.network.SecretsConfig
import com.example.core.network.awaitOpenRouterResponse
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TEXT_TIMEOUT_MS = 65_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

data class GeminiListedModel(val id: String, val name: String, val description: String, val contextLength: Int)

class GeminiAiService {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun buildTextModel(
        modelName: String,
        systemPrompt: String?,
        temperature: Float? = null,
        maxTokens: Int? = null
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                if (temperature != null) this.temperature = temperature
                if (maxTokens != null) this.maxOutputTokens = maxTokens
            },
            systemInstruction = systemPrompt?.takeIf { it.isNotBlank() }?.let {
                content { text(it) }
            }
        )
    }

    // Model availability is discovered separately. Never substitute a different model during generation.
    suspend fun listUserGeminiModels(): List<GeminiListedModel> = withContext(Dispatchers.IO) {
        val key = SecretsConfig.geminiApiKey
        if (key.isBlank()) return@withContext emptyList()
        val seenPages = mutableSetOf<String>()
        val models = linkedMapOf<String, GeminiListedModel>()
        var token = ""
        do {
            check(seenPages.add(token)) { "Google devolvió una página de modelos repetida." }
            val url = "https://generativelanguage.googleapis.com/v1beta/models".toHttpUrl().newBuilder()
                .addQueryParameter("pageSize", "1000")
                .apply { if (token.isNotEmpty()) addQueryParameter("pageToken", token) }
                .build()
            val request = Request.Builder().url(url).addHeader("x-goog-api-key", key).build()
            val page = httpClient.awaitOpenRouterResponse(request) { response, _ ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("No se pudo leer el catálogo de Google (HTTP ${response.code}). Revisa Llaves.")
                }
                JSONObject(response.body?.string().orEmpty())
            }
            val list = page.optJSONArray("models")
            for (i in 0 until (list?.length() ?: 0)) {
                val entry = list?.optJSONObject(i) ?: continue
                val rawId = entry.optString("name").removePrefix("models/")
                val id = runCatching { GeminiModelWire.exactId(rawId) }.getOrNull() ?: continue
                val methods = entry.optJSONArray("supportedGenerationMethods") ?: continue
                if (!(0 until methods.length()).any { methods.optString(it) == "generateContent" }) continue
                if (id.contains("embedding") || id.contains("-image") || id.contains("nano-banana") ||
                    id.contains("-tts") || id.contains("-live") || id.contains("computer-use") ||
                    id.contains("native-audio") || id.contains("robotics") || id.contains("audio")) continue
                models[id] = GeminiListedModel(
                    id = id,
                    name = entry.optString("displayName", id).ifBlank { id },
                    description = entry.optString("description").take(300),
                    contextLength = entry.optInt("inputTokenLimit", 0)
                )
            }
            token = page.optString("nextPageToken", "").takeUnless { it == "null" }.orEmpty()
        } while (token.isNotBlank())
        models.values.toList()
    }

    suspend fun verifyUserGeminiKey(candidateKey: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = candidateKey.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Ingresa una Gemini API Key antes de probar."))
        }
        runCatching {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models")
                .addHeader("x-goog-api-key", clean)
                .get()
                .build()
            httpClient.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Clave rechazada por Google AI Studio (HTTP ${response.code}).")
                }
                val models = JSONObject(raw).optJSONArray("models") ?: JSONArray()
                "Gemini API Key verificada · ${models.length()} modelos disponibles"
            }
        }
    }

    fun streamChat(
        modelId: String = DEFAULT_GEMINI_TEXT_MODEL,
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmaps: List<Bitmap> = emptyList(),
        attachedDocuments: List<OrbitDocumentAttachment> = emptyList(),
        temperature: Float = 0.7f,
        maxTokens: Int = 2048
    ): Flow<String> = channelFlow {
        val exactModel = GeminiModelWire.exactId(modelId)
        val textDocsBlock = DocumentAttachmentHelper.buildTextDocumentsPromptBlock(attachedDocuments)
        val composedUserMessage = if (textDocsBlock.isNotBlank()) {
            "$textDocsBlock\n\n$userMessage"
        } else {
            userMessage
        }
        val pdfDocs = attachedDocuments.filter { it.isPdf && it.pdfBytes != null }.take(2)

        val userApiKey = SecretsConfig.geminiApiKey
        if (userApiKey.isNotBlank()) {
            val reply = executeUserKeyGenerateText(
                apiKey = userApiKey,
                modelName = exactModel,
                systemPrompt = systemPrompt,
                history = history,
                userMessage = composedUserMessage,
                attachedBitmaps = attachedBitmaps,
                attachedPdfDocuments = pdfDocs,
                temperature = temperature,
                maxTokens = maxTokens.coerceAtLeast(512),
                jsonMode = false,
                onPartial = { trySend(it) }
            )
            send(reply)
            return@channelFlow
        }

        if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
            throw IllegalStateException(
                "Configura tu Gemini API Key (o las credenciales de Firebase) en el apartado Llaves para usar Gemini."
            )
        }

        val model = buildTextModel(exactModel, systemPrompt, temperature, maxTokens.coerceAtLeast(512))
        val fullText = withTimeout(TEXT_TIMEOUT_MS) {
            val chatHistory = history.map { (role, text) ->
                content(if (role == "assistant" || role == "model") "model" else "user") {
                    text(text)
                }
            }
            val userContent: Content = content("user") {
                attachedBitmaps.take(4).forEach { bmp -> image(bmp) }
                pdfDocs.forEach { doc ->
                    doc.pdfBytes?.let { bytes ->
                        inlineData(bytes = bytes, mimeType = "application/pdf")
                    }
                }
                text(composedUserMessage)
            }
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                GeminiModelWire.checkServingModel(exactModel, chunk.modelVersion)
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    send(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("El modelo Gemini devolvió una respuesta vacía.")
        }
    }

    suspend fun generateStructuredJson(
        prompt: String,
        schema: Schema,
        attachedBitmaps: List<Bitmap> = emptyList(),
        systemPrompt: String? = null,
        maxTokens: Int = 4096,
        modelId: String = DEFAULT_GEMINI_TEXT_MODEL
    ): String {
        val exactModel = GeminiModelWire.exactId(modelId)
        val userApiKey = SecretsConfig.geminiApiKey
        val raw = if (userApiKey.isNotBlank()) {
            executeUserKeyGenerateText(
                apiKey = userApiKey,
                modelName = exactModel,
                systemPrompt = systemPrompt,
                history = emptyList(),
                userMessage = "$prompt\n\nDevuelve exclusivamente un objeto JSON válido sin markdown ni texto adicional.",
                attachedBitmaps = attachedBitmaps,
                temperature = 0.55f,
                maxTokens = maxTokens,
                jsonMode = true
            )
        } else {
            if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
                throw IllegalStateException("Configura tu Gemini API Key o Firebase en Llaves antes de usar $exactModel.")
            }
            val model = Firebase.ai.generativeModel(
                modelName = exactModel,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    maxOutputTokens = maxTokens
                },
                systemInstruction = systemPrompt?.takeIf { it.isNotBlank() }?.let { content { text(it) } }
            )
            val inputContent = content {
                attachedBitmaps.take(4).forEach { bmp -> image(bmp) }
                text(prompt)
            }
            withTimeout(TEXT_TIMEOUT_MS) {
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    GeminiModelWire.checkServingModel(exactModel, chunk.modelVersion)
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }
        return extractCleanJson(raw)
            ?: throw IllegalStateException("$exactModel no devolvió una estructura JSON válida. No se usó otro modelo.")
    }

    private fun extractCleanJson(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (trimmed.isBlank()) return null

        val firstObj = trimmed.indexOf('{')
        val firstArr = trimmed.indexOf('[')
        val start = listOf(firstObj, firstArr).filter { it >= 0 }.minOrNull() ?: return null
        val isObj = start == firstObj
        val end = if (isObj) trimmed.lastIndexOf('}') else trimmed.lastIndexOf(']')
        if (end <= start) return null
        val slice = trimmed.substring(start, end + 1)
            .replace(Regex(",\\s*([}\\]])"), "$1")
        return runCatching {
            if (isObj) JSONObject(slice).toString() else JSONArray(slice).toString()
        }.getOrNull()
    }

    suspend fun generateTextUnary(
        prompt: String,
        systemPrompt: String? = null,
        modelId: String = DEFAULT_GEMINI_TEXT_MODEL
    ): String = streamChat(
        modelId = modelId, systemPrompt = systemPrompt, history = emptyList(), userMessage = prompt, temperature = 0.65f
    ).let { responses ->
        var result = ""
        responses.collect { result = it }
        result
    }

    suspend fun generatePortraitImage(prompt: String, referenceBitmap: Bitmap? = null): Bitmap {
        val userApiKey = SecretsConfig.geminiApiKey
        if (userApiKey.isNotBlank()) {
            return executeUserKeyGenerateImage(userApiKey, prompt, referenceBitmap, ATELIER_IMAGE_MODEL)
        }
        if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
            throw IllegalStateException("Configura Gemini en Llaves para usar $ATELIER_IMAGE_MODEL.")
        }
        val model = Firebase.ai.generativeModel(
            modelName = ATELIER_IMAGE_MODEL,
            generationConfig = generationConfig { responseModalities = listOf(ResponseModality.IMAGE) }
        )
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (referenceBitmap != null) {
                model.generateContent(content { image(referenceBitmap); text(prompt) })
            } else model.generateContent(prompt)
            GeminiModelWire.checkServingModel(ATELIER_IMAGE_MODEL, response.modelVersion)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
                ?: throw IllegalStateException("No se recibió imagen de $ATELIER_IMAGE_MODEL.")
        }
    }

    suspend fun generatePosterImage(
        prompt: String,
        aspectRatio: AspectRatio = AspectRatio.PORTRAIT_2x3,
        imageSize: ImageSize = ImageSize.SIZE_1K,
        useProModel: Boolean = false,
        referenceBitmap: Bitmap? = null
    ): Bitmap {
        val userApiKey = SecretsConfig.geminiApiKey
        if (userApiKey.isNotBlank()) {
            val attempt = runCatching {
                executeUserKeyGenerateImage(userApiKey, prompt, referenceBitmap)
            }
            if (attempt.isSuccess) return attempt.getOrThrow()
            if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
                throw (attempt.exceptionOrNull()
                    ?: IllegalStateException("No se pudo generar la imagen con tu Gemini API Key."))
            }
        } else if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
            throw IllegalStateException(
                "Configura tu Gemini API Key (o las credenciales de Firebase) en el apartado Llaves para generar pósters con IA."
            )
        }

        val modelName = if (useProModel) "gemini-3-pro-image" else "gemini-nano-banana-2.1"
        val posterModel = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectRatio)
                    .setImageSize(imageSize)
                    .build()
            }
        )

        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (referenceBitmap != null) {
                posterModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(prompt)
                    }
                )
            } else {
                posterModel.generateContent(prompt)
            }
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("No se recibió imagen de $modelName.")
        }
    }

    private suspend fun executeUserKeyGenerateText(
        apiKey: String,
        modelName: String,
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmaps: List<Bitmap>,
        attachedPdfDocuments: List<OrbitDocumentAttachment> = emptyList(),
        temperature: Float,
        maxTokens: Int,
        jsonMode: Boolean,
        onPartial: ((String) -> Unit)? = null
    ): String = withContext(Dispatchers.IO) {
        val exactModel = GeminiModelWire.exactId(modelName)
        val contents = JSONArray()
        history.takeLast(14).forEach { (role, text) ->
            contents.put(
                JSONObject().apply {
                    put("role", if (role == "assistant" || role == "model") "model" else "user")
                    put("parts", JSONArray().put(JSONObject().put("text", text)))
                }
            )
        }
        val userParts = JSONArray()
        attachedBitmaps.take(4).forEach { bmp ->
            val b64 = bitmapToCompressedBase64(bmp, maxDimension = 900, quality = 82)
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", b64)
                    }
                )
            )
        }
        attachedPdfDocuments.take(2).forEach { doc ->
            val pdfBytes = doc.pdfBytes ?: return@forEach
            val b64 = Base64.encodeToString(pdfBytes, Base64.NO_WRAP)
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "application/pdf")
                        put("data", b64)
                    }
                )
            )
        }
        userParts.put(JSONObject().put("text", userMessage))
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", userParts)
            }
        )

        val payload = JSONObject().apply {
            if (!systemPrompt.isNullOrBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", temperature.toDouble())
                    put("maxOutputTokens", maxTokens)
                    if (jsonMode) put("responseMimeType", "application/json")
                }
            )
        }.toString()

        val req = Request.Builder()
            .url(GeminiModelWire.generationUrl(exactModel, onPartial != null))
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toRequestBody(jsonMedia))
            .build()

        val text = httpClient.awaitOpenRouterResponse(req) { res, active ->
            val body = res.body ?: throw IllegalStateException("Google no devolvió respuesta para $exactModel.")
            if (!res.isSuccessful) throw IllegalStateException(GeminiModelWire.errorMessage(exactModel, res.code))
            val eventStream = res.header("Content-Type")?.contains("text/event-stream", ignoreCase = true) == true
            if (onPartial != null && eventStream) {
                val source = body.source()
                GeminiModelWire.readStream({ source.readUtf8Line() }, exactModel) { text ->
                    if (active()) onPartial(text)
                }
            } else GeminiModelWire.content(JSONObject(body.string()), exactModel)
        }
        if (text.isBlank()) throw IllegalStateException("$exactModel devolvió una respuesta vacía.")
        text
    }

    private suspend fun executeUserKeyGenerateImage(
        apiKey: String,
        prompt: String,
        referenceBitmap: Bitmap?,
        modelId: String = "gemini-2.5-flash-image"
    ): Bitmap = withContext(Dispatchers.IO) {
        val exactModel = GeminiModelWire.exactId(modelId)
        val parts = JSONArray()
        if (referenceBitmap != null) {
            val b64 = bitmapToCompressedBase64(referenceBitmap, maxDimension = 768, quality = 82)
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", b64)
                    }
                )
            )
        }
        parts.put(JSONObject().put("text", prompt))

        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("IMAGE")))
        }.toString()

        val req = Request.Builder()
            .url(GeminiModelWire.generationUrl(exactModel, streaming = false))
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gemini image HTTP ${res.code}")
            }
            val json = JSONObject(raw)
            GeminiModelWire.checkServingModel(exactModel, json.optString("modelVersion", "").takeUnless { it == "null" })
            val resParts = json
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            if (resParts != null) {
                for (i in 0 until resParts.length()) {
                    val inline = resParts.optJSONObject(i)?.optJSONObject("inlineData")
                        ?: resParts.optJSONObject(i)?.optJSONObject("inline_data")
                    val b64 = inline?.optString("data", "").orEmpty()
                    if (b64.isNotBlank()) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) return@withContext bmp
                    }
                }
            }
            throw IllegalStateException("Sin imagen en respuesta de clave personal.")
        }
    }

    fun bitmapToCompressedBase64(bitmap: Bitmap, maxDimension: Int = 512, quality: Int = 78): String {
        val scale = minOf(maxDimension.toFloat() / bitmap.width, maxDimension.toFloat() / bitmap.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
