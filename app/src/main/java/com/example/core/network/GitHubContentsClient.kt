package com.example.core.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Request
import okhttp3.Response
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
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

internal fun githubWriteRequest(repository: String, path: String, branch: String, html: String, token: String): Request {
    require(isValidGitHubToken(token)) { "Guarda un token fine-grained con permiso de escritura en Llaves." }
    require(branch.matches(Regex("[A-Za-z0-9_-][A-Za-z0-9_./-]{0,119}")) && !branch.endsWith("/") &&
        branch.split('/').all { it.isNotBlank() && !it.startsWith(".") && !it.endsWith(".lock") } &&
        !branch.contains("..") && !branch.equals("HEAD", true) && !branch.startsWith("refs/")) { "Indica una rama de trabajo existente." }
    require(path.trim().split('/').none { it.startsWith(".") }) { "No se puede escribir en carpetas ocultas." }
    val bytes = html.toByteArray(Charsets.UTF_8)
    require(html.isNotBlank() && bytes.size <= MAX_HTML_BYTES) { "El HTML debe tener entre 1 byte y 512 KiB." }
    val request = githubHtmlRequest(repository, path, "", token)
    val body = JSONObject()
        .put("message", "Add HTML export from Orbitchat Code Studio")
        .put("branch", branch)
        .put("content", bytes.toByteString().base64())
    // Deliberately omit a blob SHA: this endpoint can only create a new file.
    return request.newBuilder().header("Accept", "application/vnd.github+json")
        .put(body.toString().toRequestBody("application/json".toMediaType())).build()
}

internal data class GitHubWriteReview(val defaultBranch: String, val isPrivate: Boolean)

internal object GitHubContentsClient {
    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun readHtml(repository: String, path: String, ref: String, token: String): String =
        decodeGitHubHtml(execute(githubHtmlRequest(repository, path, ref, token)))

    suspend fun reviewWrite(repository: String, path: String, branch: String, html: String, token: String): GitHubWriteReview {
        val write = githubWriteRequest(repository, path, branch, html, token)
        val url = HttpUrl.Builder().scheme("https").host("api.github.com").apply {
            write.url.pathSegments.take(3).forEach { addPathSegment(it) }
        }.build()
        val metadata = execute(write.newBuilder().url(url).get().build())
        val defaultBranch = metadata.optString("default_branch").takeIf { it.isNotBlank() }
            ?: throw IOException("GitHub no informó la rama principal.")
        require(!branch.equals(defaultBranch, ignoreCase = true)) { "Elige una rama de trabajo distinta de la principal." }
        require(metadata.has("private") && !metadata.isNull("private")) { "No se pudo confirmar si el repositorio es público o privado." }
        return GitHubWriteReview(defaultBranch, metadata.getBoolean("private"))
    }

    suspend fun writeNewHtml(repository: String, path: String, branch: String, html: String, token: String, expected: GitHubWriteReview): String {
        val current = reviewWrite(repository, path, branch, html, token)
        require(current == expected) { "El destino cambió. Vuelve a revisar antes de subir." }
        val result = execute(githubWriteRequest(repository, path, branch, html, token), writing = true)
        return result.optJSONObject("commit")?.optString("sha")
            ?.takeIf { it.matches(Regex("[0-9a-f]{40}")) }
            ?: throw IOException("GitHub no devolvió el commit. Revisa la rama antes de reintentar.")
    }

    private suspend fun execute(request: Request, writing: Boolean = false): JSONObject = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                val message = if (writing) "No se pudo confirmar la subida. Revisa la rama antes de reintentar."
                    else "No se pudo conectar con GitHub."
                if (continuation.isActive) continuation.resumeWithException(IOException(message))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        if (!it.isSuccessful) throw IOException(when (it.code) {
                            401 -> "GitHub rechazó el token. Revísalo en Llaves."
                            403 -> "GitHub denegó el acceso. Revisa permisos o límites de la API."
                            404 -> "GitHub no encontró el destino o el token no tiene acceso al repositorio."
                            409, 422 -> if (writing) "GitHub rechazó el cambio. Comprueba que la rama exista, acepte commits y que el archivo no exista." else "GitHub rechazó la ruta o referencia."
                            429 -> "GitHub limitó las solicitudes. Espera antes de reintentar."
                            else -> "GitHub respondió HTTP ${it.code}."
                        })
                        val body = it.body ?: throw IOException("GitHub devolvió una respuesta vacía.")
                        val source = body.source()
                        if (source.request(MAX_JSON_BYTES + 1)) throw IOException("La respuesta de GitHub es demasiado grande.")
                        JSONObject(source.readUtf8())
                    }
                }
                if (continuation.isActive) result.fold(
                    onSuccess = { continuation.resume(it) },
                    onFailure = { e ->
                        val safe = if (e is IOException && e.message?.startsWith("GitHub") == true) e
                            else IOException(if (writing) "No se pudo confirmar la subida. Revisa la rama antes de reintentar." else "No se pudo leer la respuesta de GitHub.")
                        continuation.resumeWithException(safe)
                    }
                )
            }
        })
    }
}
