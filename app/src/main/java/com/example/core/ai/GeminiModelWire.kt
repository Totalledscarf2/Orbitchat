package com.example.core.ai

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject

const val DEFAULT_GEMINI_TEXT_MODEL = "gemini-4-hydrogen"
const val ATELIER_IMAGE_MODEL = "gemini-nano-banana-3"

internal object GeminiModelWire {
    private val slug = Regex("gemini-[a-z0-9][a-z0-9._-]{1,100}")
    private val formerlyRouted = setOf("gemini-2.5-pro", "gemini-2.5-flash")
    private val base = "https://generativelanguage.googleapis.com/".toHttpUrl()

    fun exactId(value: String): String {
        val id = value.trim().removePrefix("models/")
        require(slug.matches(id) && !id.endsWith("-latest") && !id.startsWith("gemini-2.0-") &&
            !id.startsWith("gemini-1.") && id !in formerlyRouted) {
            "El modelo ${id.take(60)} no se puede garantizar como modelo exacto. Elige un modelo vigente en el selector."
        }
        return id
    }

    fun generationUrl(id: String, streaming: Boolean): HttpUrl {
        val action = if (streaming) "streamGenerateContent" else "generateContent"
        return base.newBuilder().addPathSegments("v1beta/models")
            .addPathSegment("${exactId(id)}:$action")
            .apply { if (streaming) addQueryParameter("alt", "sse") }
            .build()
    }

    fun checkServingModel(expected: String, version: String?) {
        val actual = version?.trim()?.removePrefix("models/").orEmpty()
        if (actual.isBlank() || actual == expected) return
        val numberedRevision = actual.removePrefix("$expected-")
        if (numberedRevision != actual && Regex("(?:[0-9]{3,}|[0-9]{4}-[0-9]{2}-[0-9]{2})").matches(numberedRevision)) return
        throw IllegalStateException("Google devolvió $actual en vez de $expected. No se guardó la respuesta como si fuera el modelo seleccionado.")
    }

    fun errorMessage(expected: String, status: Int): String = when (status) {
        401, 403 -> "Google no autorizó $expected con esta clave o proyecto. Revisa Llaves o elige un modelo disponible."
        404 -> "$expected no está disponible para esta clave o para este método de Gemini. Actualiza el catálogo y elige otro modelo. No cambié de modelo."
        429 -> "Google alcanzó el límite de solicitudes para $expected. Espera un momento o elige otro modelo."
        503, 504 -> "$expected no está disponible temporalmente. Reintenta sin cambiar de modelo."
        else -> "Google no pudo completar la solicitud a $expected (HTTP $status)."
    }

    fun content(json: JSONObject, expected: String): String {
        if (json.has("error") && !json.isNull("error")) {
            val status = json.optJSONObject("error")?.optInt("code", 500) ?: 500
            throw IllegalStateException(errorMessage(expected, status))
        }
        checkServingModel(expected, json.optString("modelVersion", "").takeUnless { it == "null" })
        val candidate = json.optJSONArray("candidates")?.optJSONObject(0)
        val finish = candidate?.optString("finishReason").orEmpty()
        if (finish in setOf("SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII", "MODEL_ARMOR") ||
            json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty().let { it.isNotBlank() && it != "BLOCK_REASON_UNSPECIFIED" }) {
            throw IllegalStateException("$expected bloqueó esta solicitud o respuesta.")
        }
        val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
        return buildString {
            for (i in 0 until (parts?.length() ?: 0)) {
                val part = parts?.optJSONObject(i) ?: continue
                if (!part.optBoolean("thought", false) && !part.isNull("text")) append(part.optString("text", ""))
            }
        }
    }

    fun readStream(readLine: () -> String?, expected: String, onPartial: (String) -> Unit): String {
        val total = StringBuilder()
        val event = StringBuilder()
        var finished = false
        fun flush() {
            if (event.isEmpty()) return
            val raw = event.toString().trim()
            event.clear()
            if (raw == "[DONE]") {
                finished = true
                return
            }
            if (raw.isBlank()) return
            val json = JSONObject(raw)
            val part = content(json, expected)
            val reason = json.optJSONArray("candidates")?.optJSONObject(0)?.optString("finishReason").orEmpty()
            if (reason.isNotBlank() && reason != "FINISH_REASON_UNSPECIFIED") finished = true
            if (part.isNotEmpty()) {
                total.append(part)
                onPartial(total.toString())
            }
        }
        while (true) {
            val line = readLine() ?: break
            when {
                line.isEmpty() -> flush()
                line.startsWith("data:") -> {
                    if (event.isNotEmpty()) event.append('\n')
                    event.append(line.removePrefix("data:").removePrefix(" "))
                }
            }
        }
        flush()
        if (!finished) throw IllegalStateException("Se interrumpió la respuesta de $expected.")
        return total.toString()
    }
}
