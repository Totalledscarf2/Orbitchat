package com.example.core.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.core.firebase.OrbitFirebaseBootstrap
import com.example.core.network.SecretsConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiAiService"
private const val PRIMARY_TEXT_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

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
        level: ThinkingLevel,
        systemPrompt: String?,
        temperature: Float? = null,
        maxTokens: Int? = null
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                if (temperature != null) this.temperature = temperature
                if (maxTokens != null) this.maxOutputTokens = maxTokens
            },
            systemInstruction = systemPrompt?.takeIf { it.isNotBlank() }?.let {
                content { text(it) }
            }
        )
    }

    private val defaultPrimaryModel by lazy {
        buildTextModel(PRIMARY_TEXT_MODEL, ThinkingLevel.LOW, null)
    }

    private val defaultFallbackModel by lazy {
        buildTextModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL, null)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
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
        modelId: String = PRIMARY_TEXT_MODEL,
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmaps: List<Bitmap> = emptyList(),
        attachedDocuments: List<OrbitDocumentAttachment> = emptyList(),
        temperature: Float = 0.7f,
        maxTokens: Int = 2048,
        onResolvedModel: (String) -> Unit = {}
    ): Flow<String> = kotlinx.coroutines.flow.channelFlow {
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
                systemPrompt = systemPrompt,
                history = history,
                userMessage = composedUserMessage,
                attachedBitmaps = attachedBitmaps,
                attachedPdfDocuments = pdfDocs,
                temperature = temperature,
                maxTokens = maxTokens.coerceAtLeast(512),
                jsonMode = false,
                modelIds = listOf(modelId, FALLBACK_TEXT_MODEL).distinct(),
                includeOrbitIdentity = true,
                onResolvedModel = onResolvedModel
            )
            send(reply)
            return@channelFlow
        }

        if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
            throw IllegalStateException(
                "Configura tu Gemini API Key (o las credenciales de Firebase) en el apartado Llaves para usar Gemini."
            )
        }

        val primaryLevel = if (modelId == FALLBACK_TEXT_MODEL) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        val primary = buildTextModel(modelId, primaryLevel, orbitModelIdentityPrompt(systemPrompt, modelId), temperature, maxTokens.coerceAtLeast(512))
        val fallback = buildTextModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL, orbitModelIdentityPrompt(systemPrompt, FALLBACK_TEXT_MODEL), temperature, maxTokens.coerceAtLeast(512))

        val fullText = runWithFallback(primary, fallback) { model ->
            onResolvedModel(if (model === primary) modelId else FALLBACK_TEXT_MODEL)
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
        maxTokens: Int = 4096
    ): String {
        val userApiKey = SecretsConfig.geminiApiKey
        if (userApiKey.isNotBlank()) {
            val effectiveMaxTokens = maxTokens.coerceAtLeast(8192)
            val raw = executeUserKeyGenerateText(
                apiKey = userApiKey,
                systemPrompt = systemPrompt,
                history = emptyList(),
                userMessage = "$prompt\n\nDevuelve exclusivamente un objeto JSON válido sin markdown ni texto adicional.",
                attachedBitmaps = attachedBitmaps,
                temperature = 0.55f,
                maxTokens = effectiveMaxTokens,
                jsonMode = true
            )
            extractCleanJson(raw)?.let { return it }
            val retryRaw = executeUserKeyGenerateText(
                apiKey = userApiKey,
                systemPrompt = systemPrompt,
                history = emptyList(),
                userMessage = "$prompt\n\nResponde ÚNICAMENTE con JSON válido.",
                attachedBitmaps = attachedBitmaps,
                temperature = 0.35f,
                maxTokens = effectiveMaxTokens,
                jsonMode = true
            )
            return extractCleanJson(retryRaw)
                ?: throw IllegalStateException("Tu Gemini API Key devolvió JSON vacío o malformado tras reintento.")
        }

        if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
            throw IllegalStateException(
                "Configura tu Gemini API Key (o las credenciales de Firebase) en el apartado Llaves para generar estructuras con Gemini."
            )
        }

        fun makeModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = systemPrompt?.takeIf { it.isNotBlank() }?.let { content { text(it) } }
        )

        val primary = makeModel(PRIMARY_TEXT_MODEL, ThinkingLevel.LOW)
        val fallback = makeModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL)

        val inputContent = content {
            attachedBitmaps.take(4).forEach { bmp -> image(bmp) }
            text(prompt)
        }

        val rawJson = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val cleaned = extractCleanJson(rawJson)
        if (cleaned != null) return cleaned

        // Automatic retry once against fallback model if output was truncated or malformed
        val retryRaw = withTimeout(FALLBACK_TIMEOUT_MS) {
            val buffer = StringBuilder()
            fallback.generateContentStream(inputContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return extractCleanJson(retryRaw)
            ?: throw IllegalStateException("El modelo devolvió JSON vacío o malformado tras reintento.")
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

    suspend fun generateTextUnary(prompt: String, systemPrompt: String? = null): String {
        val userApiKey = SecretsConfig.geminiApiKey
        if (userApiKey.isNotBlank()) {
            return executeUserKeyGenerateText(
                apiKey = userApiKey,
                systemPrompt = systemPrompt,
                history = emptyList(),
                userMessage = prompt,
                attachedBitmaps = emptyList(),
                temperature = 0.65f,
                maxTokens = 2048,
                jsonMode = false
            )
        }
        if (!OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
            throw IllegalStateException(
                "Configura tu Gemini API Key (o las credenciales de Firebase) en el apartado Llaves para usar Gemini."
            )
        }
        val primary = if (systemPrompt == null) defaultPrimaryModel else buildTextModel(PRIMARY_TEXT_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = if (systemPrompt == null) defaultFallbackModel else buildTextModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL, systemPrompt)
        val result = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (result.isBlank()) throw IllegalStateException("El modelo devolvió una respuesta vacía.")
        return result
    }

    suspend fun generatePortraitImage(prompt: String, referenceBitmap: Bitmap? = null): Bitmap {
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
                "Configura tu Gemini API Key (o las credenciales de Firebase) en el apartado Llaves para generar imágenes."
            )
        }

        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (referenceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(prompt)
                    }
                )
            } else {
                imageModel.generateContent(prompt)
            }
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("No se recibió imagen del modelo Nano Banana 2.1.")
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
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmaps: List<Bitmap>,
        attachedPdfDocuments: List<OrbitDocumentAttachment> = emptyList(),
        temperature: Float,
        maxTokens: Int,
        jsonMode: Boolean,
        modelIds: List<String> = listOf(PRIMARY_TEXT_MODEL, FALLBACK_TEXT_MODEL),
        includeOrbitIdentity: Boolean = false,
        onResolvedModel: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (modelName in modelIds) {
            val attempt = runCatching {
                callRestGenerateContent(
                    apiKey = apiKey,
                    modelName = modelName,
                    systemPrompt = if (includeOrbitIdentity) orbitModelIdentityPrompt(systemPrompt, modelName) else systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    attachedBitmaps = attachedBitmaps,
                    attachedPdfDocuments = attachedPdfDocuments,
                    temperature = temperature,
                    maxTokens = maxTokens,
                    jsonMode = jsonMode
                )
            }
            if (attempt.isSuccess) {
                onResolvedModel(modelName)
                return@withContext attempt.getOrThrow()
            }
            lastError = attempt.exceptionOrNull()
            if (lastError is CancellationException) throw lastError
        }
        throw (lastError ?: IllegalStateException("Error al consultar Gemini con tu API Key."))
    }

    private fun callRestGenerateContent(
        apiKey: String,
        modelName: String,
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmaps: List<Bitmap>,
        attachedPdfDocuments: List<OrbitDocumentAttachment> = emptyList(),
        temperature: Float,
        maxTokens: Int,
        jsonMode: Boolean
    ): String {
        val contents = JSONArray()
        history.takeLast(180).forEach { (role, text) ->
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
                    if (jsonMode) {
                        put("responseMimeType", "application/json")
                    }
                }
            )
        }.toString()

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gemini API Key error HTTP ${res.code}: ${raw.take(220)}")
            }
            val json = JSONObject(raw)
            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }
            }
            if (text.isBlank()) throw IllegalStateException("Gemini devolvió una respuesta vacía.")
            return text
        }
    }

    private suspend fun executeUserKeyGenerateImage(
        apiKey: String,
        prompt: String,
        referenceBitmap: Bitmap?
    ): Bitmap = withContext(Dispatchers.IO) {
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
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gemini image HTTP ${res.code}")
            }
            val resParts = JSONObject(raw)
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
