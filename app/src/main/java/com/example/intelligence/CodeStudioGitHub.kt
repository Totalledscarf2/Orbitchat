package com.example.intelligence

import android.util.Base64
import com.example.core.local.CodeProjectFiles
import com.example.core.local.codeStudioHash
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class GitTarget(val repository: String, val branch: String, val folder: String = "") {
    val parts: List<String> get() = repository.split("/")
    fun checked(): GitTarget {
        require(parts.size == 2 && parts.all { it.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && it != "." && it != ".." }) { "Usa propietario/repositorio." }
        validateGitBranch(branch)
        if (folder.isNotEmpty()) require(folder.length <= 150 && folder.split('/').all { it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]{0,63}")) && it != "." && it != ".." }) { "Carpeta inválida." }
        return this
    }
}

internal fun validateGitBranch(branch: String) {
    require(branch.length in 1..120 && branch.split('/').all {
        it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]*")) && !it.endsWith(".") && !it.endsWith(".lock") && !it.contains("..")
    }) { "Nombre de rama inválido." }
}

internal data class GitFileChange(val path: String, val before: String?, val after: String, val kind: String)
internal data class GitImportSnapshot(
    val target: GitTarget, val head: String, val tree: String, val files: Map<String,String>,
    val skipped: List<String>, val isPublic: Boolean, val hasPages: Boolean
)
internal data class GitPublishPlan(
    val source: GitImportSnapshot, val branch: String, val title: String, val changes: List<GitFileChange>,
    val files: Map<String,String>, val pwaPages: Boolean
)
internal data class GitPublishResult(val branchUrl: String, val commit: String, val pullRequestUrl: String? = null, val pagesUrl: String? = null, val warning: String? = null)

internal fun gitFileChanges(old: Map<String,String>, new: Map<String,String>): List<GitFileChange> =
    new.toSortedMap().mapNotNull { (path, value) ->
        if (old[path] == value) null else GitFileChange(path, old[path], value, if (path in old) "Actualizar" else "Crear")
    }

private class GitApiError(val status: Int): IOException("GitHub respondió HTTP $status. Verifica permisos, rama y límites de API.")

/**
 * Native, session-only PAT. Requests never follow redirects, use a fixed HTTPS
 * API origin, do not log credentials, and are cancellable. No WebView bridge.
 */
internal class CodeStudioGitHub(private val token: String) {
    companion object {
        private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .connectTimeout(15,TimeUnit.SECONDS).readTimeout(25,TimeUnit.SECONDS).callTimeout(40,TimeUnit.SECONDS).build()
    }

    private suspend fun api(target: GitTarget, method: String, route: List<String>, payload: JSONObject? = null, query: Pair<String,String>? = null): JSONObject {
        target.checked()
        require(token.none { it.isWhitespace() } && token.length <= 512) { "Token inválido." }
        val url = "https://api.github.com/".toHttpUrl().newBuilder().apply {
            addPathSegment("repos"); target.parts.forEach { addPathSegment(it) }
            route.forEach { addPathSegment(it) }
            query?.let { addQueryParameter(it.first,it.second) }
        }.build()
        val request = Request.Builder().url(url).header("Accept","application/vnd.github+json")
            .header("X-GitHub-Api-Version","2026-03-10")
            .apply { if (token.isNotBlank()) header("Authorization","Bearer $token") }
            .method(method,payload?.toString()?.toRequestBody("application/json".toMediaType())).build()
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(IOException("No se pudo conectar con GitHub."))
                }
                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        try {
                            if (!it.isSuccessful) throw GitApiError(it.code)
                            val body = it.body ?: error("GitHub no devolvió contenido.")
                            val json = JSONObject(readBounded(body.byteStream(), 12_000_000).toString(Charsets.UTF_8))
                            if (continuation.isActive) continuation.resume(json)
                        } catch (e: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(e)
                        }
                    }
                }
            })
        }
    }

    private suspend fun head(target: GitTarget): String =
        api(target,"GET",listOf("git","ref","heads") + target.branch.split('/')).getJSONObject("object").getString("sha").also(::requireSha)

    private fun requireSha(sha: String) { require(sha.matches(Regex("[a-f0-9]{40}"))) { "SHA de Git inválido." } }

    suspend fun importSnapshot(target: GitTarget, requireEntry: Boolean = true): GitImportSnapshot {
        val repo = api(target,"GET",emptyList())
        val sha = head(target)
        val treeSha = api(target,"GET",listOf("git","commits",sha)).getJSONObject("tree").getString("sha").also(::requireSha)
        val tree = api(target,"GET",listOf("git","trees",treeSha),query="recursive" to "1")
        require(!tree.optBoolean("truncated")) { "El árbol remoto está truncado. Usa un repositorio más pequeño." }
        val entries = tree.getJSONArray("tree")
        val prefix = target.folder.takeIf { it.isNotEmpty() }?.plus("/") ?: ""
        val files = linkedMapOf<String,String>()
        val skipped = mutableListOf<String>()
        var total = 0L
        for (i in 0 until entries.length()) {
            val row = entries.getJSONObject(i)
            val remote = row.getString("path")
            if (!remote.startsWith(prefix)) continue
            val path = remote.removePrefix(prefix)
            val type = row.getString("type")
            if (type == "tree") continue
            val compatible = runCatching { CodeProjectFiles.validatePath(path) }.isSuccess &&
                path != ARCHIVE_MANIFEST && type == "blob" && row.optString("mode") == "100644"
            if (!compatible) { skipped.add(remote.take(180)); continue }
            val size = row.optLong("size", -1)
            require(size in 0..CodeProjectFiles.MAX_FILE_BYTES.toLong()) { "Archivo remoto demasiado grande: $path" }
            total += size
            require(files.size < CodeProjectFiles.MAX_FILES && total <= CodeProjectFiles.MAX_PROJECT_BYTES) { "La carpeta remota supera los límites de Code Studio." }
            val blobSha = row.getString("sha").also(::requireSha)
            val data = api(target,"GET",listOf("git","blobs",blobSha))
            require(data.getString("encoding") == "base64")
            val decoded = Base64.decode(data.getString("content"),Base64.DEFAULT)
            require(decoded.size.toLong() == size) { "Tamaño de blob remoto incorrecto." }
            // Verify the Git blob object, not just the JSON-supplied length.
            val digest = java.security.MessageDigest.getInstance("SHA-1")
            digest.update("blob ${decoded.size}\u0000".toByteArray(Charsets.UTF_8))
            val actual = digest.digest(decoded).joinToString("") { "%02x".format(it.toInt() and 255) }
            require(actual == blobSha) { "Hash de blob remoto incorrecto." }
            files[path] = decodeProjectBytes(path,decoded)
        }
        require(files.keys.map { it.lowercase() }.distinct().size == files.size) { "Rutas remotas duplicadas." }
        if (requireEntry) {
            CodeProjectFiles.validate(files)
            require(isCompleteCodeStudioHtml(files.getValue(CodeProjectFiles.ENTRY))) { "La carpeta necesita index.html completo." }
        }
        return GitImportSnapshot(target,sha,treeSha,files,skipped,!repo.getBoolean("private"),repo.optBoolean("has_pages"))
    }

    suspend fun prepare(target: GitTarget, branch: String, title: String, files: Map<String,String>, pages: Boolean): GitPublishPlan {
        validateGitBranch(branch)
        require(branch != target.branch) { "Escoge una rama nueva; Orbit no sobrescribe ramas existentes." }
        validateExport(files)
        require(token.isNotBlank()) { "Es necesario un token con permisos de escritura." }
        val source = if (pages) {
            // Pages uses a new root commit of only reviewed PWA files, never inherits unrelated files.
            val repo = api(target,"GET",emptyList())
            require(!repo.getBoolean("private") && !repo.optBoolean("has_pages")) { "Usa un repositorio público sin un sitio Pages existente." }
            GitImportSnapshot(target,head(target),"",emptyMap(),emptyList(),true,false)
        } else importSnapshot(target,requireEntry=false)
        val content = if (pages) CodeStudioArchive.pwaFiles(title,files) else files
        val prefix=if(target.folder.isEmpty()) "" else "${target.folder}/"
        val remotePaths=source.files.keys.map { prefix+it } + source.skipped
        for(path in content.keys) {
            val remote=prefix+path
            val lower=remote.lowercase()
            require(remotePaths.none { existing ->
                val candidate=existing.lowercase()
                (candidate==lower && (existing!=remote || path !in source.files)) ||
                    candidate.startsWith("$lower/") || lower.startsWith("$candidate/")
            }) { "La ruta $remote coincide con otro archivo o árbol remoto. Elige otra carpeta." }
        }
        val changes = gitFileChanges(source.files,content) + if(pages) listOf(GitFileChange(".nojekyll",null,"","Crear (desactivar Jekyll)")) else emptyList()
        require(changes.isNotEmpty()) { "No hay archivos que publicar; no se crea un commit vacío." }
        return GitPublishPlan(source,branch,title,changes,content,pages)
    }

    /** Only call after a user approves the displayed immutable plan. Never PATCH/force a remote ref. */
    suspend fun publish(plan: GitPublishPlan, message: String, openPr: Boolean): GitPublishResult {
        require(token.isNotBlank() && message.isNotBlank() && message.length <= 200)
        val target = plan.source.target
        check(head(target) == plan.source.head) { "La rama base cambió. Genera un diff nuevo." }
        try {
            head(target.copy(branch=plan.branch))
            error("La rama de destino ya existe. Elige una rama nueva.")
        } catch (e: GitApiError) { if(e.status!=404) throw e }
        if (plan.pwaPages) {
            val repo = api(target,"GET",emptyList())
            require(!repo.getBoolean("private") && !repo.optBoolean("has_pages")) { "La configuración de Pages cambió." }
            require(target.folder.isEmpty()) { "Pages se publica desde la raíz." }
        }
        validateExport(plan.files)
        val tree = JSONArray()
        for (change in plan.changes) {
            val bytes = if(plan.pwaPages && change.path==".nojekyll" && change.after.isEmpty()) byteArrayOf()
                else CodeProjectFiles.bytesFor(change.path,change.after)
            val sha = api(target,"POST",listOf("git","blobs"),JSONObject().put("encoding","base64").put("content",Base64.encodeToString(bytes,Base64.NO_WRAP))).getString("sha").also(::requireSha)
            val remotePath = if (target.folder.isEmpty()) change.path else "${target.folder}/${change.path}"
            tree.put(JSONObject().put("path",remotePath).put("mode","100644").put("type","blob").put("sha",sha))
        }
        val treeBody = JSONObject().put("tree",tree)
        if (!plan.pwaPages) treeBody.put("base_tree",plan.source.tree)
        val treeSha = api(target,"POST",listOf("git","trees"),treeBody).getString("sha").also(::requireSha)
        val parents = if (plan.pwaPages) JSONArray() else JSONArray(listOf(plan.source.head))
        val commit = api(target,"POST",listOf("git","commits"),JSONObject().put("message",message).put("tree",treeSha).put("parents",parents)).getString("sha").also(::requireSha)
        check(head(target) == plan.source.head) { "La base cambió durante la preparación. No se creó la rama." }
        api(target,"POST",listOf("git","refs"),JSONObject().put("ref","refs/heads/${plan.branch}").put("sha",commit))
        val branchUrl = "https://github.com/${target.repository}/tree/${plan.branch}"
        var result = GitPublishResult(branchUrl,commit)
        // Once a branch exists, ancillary failures are reported separately. Never retry creation silently.
        if (plan.pwaPages) {
            try {
                val site = api(target,"POST",listOf("pages"),JSONObject().put("build_type","legacy").put("source",JSONObject().put("branch",plan.branch).put("path","/")))
                result = result.copy(pagesUrl=site.optString("html_url").takeIf { it.startsWith("https://") },warning="Pages solicitada; verifica el despliegue antes de compartir el enlace.")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                result = result.copy(warning="Rama PWA creada; no se pudo activar Pages. Comprueba el estado en Settings → Pages.")
            }
        } else if (openPr) {
            try {
                val pr = api(target,"POST",listOf("pulls"),JSONObject().put("title",message).put("head",plan.branch).put("base",target.branch).put("body","Cambios revisados en Orbit Code Studio."))
                result = result.copy(pullRequestUrl=pr.optString("html_url").takeIf { it.startsWith("https://github.com/") })
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                result = result.copy(warning="Rama y commit creados. No se pudo abrir la pull request; créala manualmente desde GitHub.")
            }
        }
        return result
    }
}
