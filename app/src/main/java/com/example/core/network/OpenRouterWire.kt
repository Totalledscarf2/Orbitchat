package com.example.core.network

import java.io.IOException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import org.json.JSONArray

internal data class OpenRouterCompletion(
    val content: String,
    val message: JSONObject?,
    val promptTokens: Int,
    val completionTokens: Int,
    val reportedCostUsd: Double?
)

internal class OpenRouterRequestException(message: String) : IOException(message)

internal object OpenRouterWire {
    private fun JSONObject.text(key: String): String =
        if (isNull(key)) "" else optString(key, "")

    private fun pricedUsage(usage: JSONObject?): Double? =
        usage?.takeUnless { it.isNull("cost") }?.optDouble("cost")
            ?.takeIf { it.isFinite() && it >= 0.0 }

    private fun failOnProviderError(root: JSONObject, choice: JSONObject?) {
        val error = root.optJSONObject("error") ?: choice?.optJSONObject("error")
        if (error != null || choice?.text("finish_reason") == "error") {
            val message = error?.text("message").orEmpty().trim().take(240)
            throw OpenRouterRequestException(message.ifBlank { "OpenRouter informó un error durante la generación." })
        }
    }

    fun httpFailure(status: Int, raw: String, retryAfter: String?): OpenRouterRequestException {
        val fallback = when (status) {
            401 -> "Revisa la clave de OpenRouter en Llaves."
            402 -> "Revisa tus créditos o el límite de la clave de OpenRouter."
            429 -> retryAfter?.trim()?.toIntOrNull()?.takeIf { it >= 0 }
                ?.let { "Límite de solicitudes. Reintenta en aproximadamente $it s." }
                ?: "Límite de solicitudes. Espera antes de reintentar."
            in 500..599 -> "El proveedor no respondió correctamente. Intenta de nuevo."
            else -> "No se pudo completar la solicitud."
        }
        val apiMessage = runCatching { JSONObject(raw).optJSONObject("error")?.text("message") }
            .getOrNull().orEmpty().trim().take(240)
        return OpenRouterRequestException("OpenRouter (HTTP $status): $fallback" +
            if (apiMessage.isNotBlank() && status != 429) " $apiMessage" else "")
    }

    fun parseJson(raw: String): OpenRouterCompletion {
        val root = JSONObject(raw)
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
        failOnProviderError(root, choice)
        val message = choice?.optJSONObject("message")
        val usage = root.optJSONObject("usage")
        return OpenRouterCompletion(
            message?.text("content").orEmpty(), message,
            usage?.optInt("prompt_tokens", 0) ?: 0,
            usage?.optInt("completion_tokens", 0) ?: 0,
            pricedUsage(usage)
        )
    }

    fun parseStream(readLine: () -> String?, onPartial: (String) -> Unit): OpenRouterCompletion {
        val content = StringBuilder()
        val event = StringBuilder()
        var usage: JSONObject? = null
        var sawFinish = false
        val calls = sortedMapOf<Int, JSONObject>()
        val details = sortedMapOf<Int, JSONObject>()

        fun merge(target: JSONObject, chunk: JSONObject) {
            val keys = chunk.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (chunk.isNull(key) || key == "index") continue
                val value = chunk.get(key)
                when {
                    value is JSONObject -> {
                        val nested = target.optJSONObject(key) ?: JSONObject()
                        merge(nested, value)
                        target.put(key, nested)
                    }
                    value is String && key in setOf("arguments", "text", "data", "summary", "signature") ->
                        target.put(key, target.text(key) + value)
                    else -> target.put(key, value)
                }
            }
        }

        fun collectParts(array: JSONArray?, parts: MutableMap<Int, JSONObject>) {
            if (array == null) return
            for (i in 0 until array.length()) {
                val chunk = array.getJSONObject(i)
                val index = chunk.optInt("index", i)
                merge(parts.getOrPut(index) { JSONObject() }, chunk)
            }
        }
        var done = false

        fun dispatch() {
            if (event.isEmpty()) return
            val payload = event.toString().trim()
            event.clear()
            if (payload.isEmpty()) return
            if (payload == "[DONE]") {
                done = true
                return
            }
            val root = JSONObject(payload)
            val choice = root.optJSONArray("choices")?.optJSONObject(0)
            failOnProviderError(root, choice)
            root.optJSONObject("usage")?.let { usage = it }
            if (!choice?.text("finish_reason").isNullOrBlank()) sawFinish = true
            val fragment = choice?.optJSONObject("delta")
            collectParts(fragment?.optJSONArray("tool_calls"), calls)
            collectParts(fragment?.optJSONArray("reasoning_details"), details)
            val delta = fragment?.text("content").orEmpty()
            if (delta.isNotEmpty()) {
                content.append(delta)
                onPartial(content.toString())
            }
        }

        while (!done) {
            val line = readLine() ?: break
            when {
                line.isEmpty() -> dispatch()
                line.startsWith("data:") -> {
                    if (event.isNotEmpty()) event.append('\n')
                    event.append(line.removePrefix("data:").removePrefix(" "))
                }
                // Comment/keep-alive, event name, ID and retry fields contain no model text.
            }
        }
        if (!done) dispatch()
        if (!done && !sawFinish) throw OpenRouterRequestException("Se interrumpió la respuesta de OpenRouter. Puedes reintentar.")
        val accounting = usage
        return OpenRouterCompletion(
            content.toString(), if (calls.isEmpty()) null else JSONObject().apply {
                put("role", "assistant")
                put("content", if (content.isEmpty()) JSONObject.NULL else content.toString())
                put("tool_calls", JSONArray(calls.values.toList()))
                if (details.isNotEmpty()) put("reasoning_details", JSONArray(details.map { (i, obj) -> obj.put("index", i) }))
            },
            accounting?.optInt("prompt_tokens", 0) ?: 0,
            accounting?.optInt("completion_tokens", 0) ?: 0,
            pricedUsage(accounting)
        )
    }
}

internal suspend fun <T> Call.Factory.awaitOpenRouterResponse(request: Request, read: (Response, () -> Boolean) -> T): T =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWith(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!continuation.isActive) return
                    val output = runCatching { read(it) { continuation.isActive && !call.isCanceled() } }
                    if (continuation.isActive) continuation.resumeWith(output)
                }
            }
        })
    }
