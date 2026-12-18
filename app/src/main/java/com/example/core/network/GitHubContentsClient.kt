package com.example.core.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.ByteString.Companion.decodeBase64
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val MAX_HTML_BYTES = 512 * 1024
private const val MAX_JSON_BYTES = 800_000L

internal fun isValidGitHubToken(value: String): Boolean =
    value.matches(Regex("github_pat_[A-Za-z0-9_]{20,490}"))

internal fun githubHtmlRequest(repository: String, path: String, ref: String, token: String): Request {
    val repo = repository.trim().split('/')
    require(repo.size == 2 && repo.all { it.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && it != "." && it != ".." }) {
        "Indica el repositorio como propietario/repositorio."
    }
    val file = path.trim().split('/')
    require(path.length <= 512 && file.all { it.isNotBlank() && it != "." && it != ".." && it.none { c -> c.isISOControl() || c == '\\' } } &&
        file.last().endsWith(".html", ignoreCase = true)) { "Indica una ruta relativa a un archivo .html." }
    require(ref.length <= 200 && ref.none { it.isISOControl() }) { "Referencia de Git inválida." }
    require(token.isEmpty() || isValidGitHubToken(token)) { "Guarda un token personal válido en Llaves." }
    val url = HttpUrl.Builder().scheme("https").host("api.github.com")
        .addPathSegment("repos").addPathSegment(repo[0]).addPathSegment(repo[1]).addPathSegment("contents")
        .apply {
            file.forEach { addPathSegment(it) }
            if (ref.isNotBlank()) addQueryParameter("ref", ref.trim())
        }.build()
    return Request.Builder().url(url).get()
        .header("Accept", "application/vnd.github.object")
        .header("X-GitHub-Api-Version", "2026-03-10")
        .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
        .build()
}

internal fun decodeGitHubHtml(metadata: JSONObject): String {
    require(metadata.optString("type") == "file" && metadata.optString("encoding") == "base64") {
        "GitHub no devolvió un archivo HTML individual."
    }
    require(metadata.optInt("size", -1) in 1..MAX_HTML_BYTES) {
        "El HTML está vacío o supera los 512 KiB admitidos."
    }
    val bytes = metadata.optString("content").decodeBase64()?.toByteArray()
    require(bytes != null && bytes.size == metadata.optInt("size") && bytes.size <= MAX_HTML_BYTES) {
        "GitHub devolvió contenido incompleto."
    }
    return try {
        bytes.decodeToString(throwOnInvalidSequence = true).also {
            require(it.isNotBlank()) { "El archivo HTML está vacío." }
        }
    } catch (_: java.nio.charset.CharacterCodingException) {
        throw IOException("El HTML no está codificado en UTF-8.")
    }
}

internal object GitHubContentsClient {
    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun readHtml(repository: String, path: String, ref: String, token: String): String =
        suspendCancellableCoroutine { continuation ->
            val request = try { githubHtmlRequest(repository, path, ref, token) }
            catch (e: IllegalArgumentException) {
                continuation.resumeWithException(e)
                return@suspendCancellableCoroutine
            }
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(IOException("No se pudo conectar con GitHub."))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) throw IOException(when (it.code) {
                                401 -> "GitHub rechazó el token. Revísalo en Llaves."
                                403 -> "GitHub denegó el acceso. Revisa permisos o límites de la API."
                                404 -> "GitHub no encontró el archivo o el token no tiene acceso al repositorio."
                                429 -> "GitHub limitó las solicitudes. Espera antes de reintentar."
                                else -> "GitHub respondió HTTP ${it.code}."
                            })
                            val body = it.body ?: throw IOException("GitHub devolvió una respuesta vacía.")
                            val source = body.source()
                            if (source.request(MAX_JSON_BYTES + 1)) throw IOException("La respuesta de GitHub es demasiado grande.")
                            decodeGitHubHtml(JSONObject(source.readUtf8()))
                        }
                    }
                    if (continuation.isActive) result.fold(
                        onSuccess = { continuation.resume(it) },
                        onFailure = { e ->
                            // Do not surface raw HTTP/JSON details or credential material.
                            val safe = when (e) {
                                is IllegalArgumentException -> e
                                is IOException -> if (e.javaClass == IOException::class.java &&
                                    e.message?.startsWith("GitHub") == true) e else IOException("No se pudo leer el HTML de GitHub.")
                                else -> IOException("No se pudo leer el HTML de GitHub.")
                            }
                            continuation.resumeWithException(safe)
                        }
                    )
                }
            })
        }
}
