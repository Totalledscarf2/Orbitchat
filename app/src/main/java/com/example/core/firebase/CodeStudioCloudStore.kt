package com.example.core.firebase

import com.example.core.local.OrbitCodeApp
import com.example.core.local.OrbitCodeAppVersion
import com.example.core.local.CodeProjectFiles
import com.example.core.local.codeStudioHash
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import android.util.Base64

data class CodeCloudRecord(val app: OrbitCodeApp, val token: String)
data class CodeCloudSnapshot(
    val records: List<CodeCloudRecord>,
    val authoritative: Boolean,
    val tombstones: Map<String, String?> = emptyMap(),
    val warning: String? = null
)

/**
 * Immutable, content-addressed payloads. The head is published only after all
 * referenced chunks exist. Reusing a revision reuses its stored chunks.
 * No code is ever shortened to fit Firestore.
 */
internal class CodeStudioCloudStore(private val project: DocumentReference) {
    private data class BlobRef(val hash: String, val count: Int) {
        fun json() = JSONObject().put("hash", hash).put("count", count)
        companion object {
            fun parse(json: JSONObject): BlobRef {
                val hash = json.getString("hash")
                val count = json.getInt("count")
                require(hash.matches(Regex("[a-f0-9]{64}")) && count in 1..MAX_CHUNKS) { "Referencia de Code Studio inválida." }
                return BlobRef(hash, count)
            }
        }
    }

    suspend fun upload(app: OrbitCodeApp): Pair<String, Int> {
        val current = put(app.htmlCode)
        val revisions = JSONArray()
        for (version in app.versions) {
            val vRefs = uploadFiles(version.files)
            val json = version.copy(files = emptyMap()).toJson()
            if (vRefs.length() > 0) json.put("fileRefs", vRefs)
            revisions.put(put(json.toString()).json())
        }
        val fileRefs = uploadFiles(app.files)
        val historyRef = if (app.agentHistory.isNotEmpty()) put(JSONArray(app.agentHistory.map { it.toJson() }).toString()) else null
        val proposalRef = app.pendingProposal?.let { put(it) }
        val manifest = app.copy(files = emptyMap(), versions = emptyList(), agentHistory = emptyList(), pendingProposal = null).toJson().apply {
            remove("htmlCode")
            remove("versions")
            put("current", current.json())
            put("revisionRefs", revisions)
            if (fileRefs.length() > 0) put("fileRefs", fileRefs)
            historyRef?.let { put("historyRef", it.json()) }
            proposalRef?.let { put("proposalRef", it.json()) }
        }
        val ref = put(manifest.toString())
        return ref.hash to ref.count
    }

    suspend fun download(hash: String, count: Int): OrbitCodeApp {
        val manifest = JSONObject(get(BlobRef.parse(JSONObject().put("hash", hash).put("count", count))))
        val current = get(BlobRef.parse(manifest.getJSONObject("current")))
        val refs = manifest.getJSONArray("revisionRefs")
        val versions = JSONArray()
        for (i in 0 until refs.length()) {
            val versionJson = JSONObject(get(BlobRef.parse(refs.getJSONObject(i))))
            downloadFiles(versionJson)
            checkNotNull(OrbitCodeAppVersion.fromJson(versionJson)) { "Revisión remota ilegible." }
            versions.put(versionJson)
        }
        downloadFiles(manifest)
        manifest.optJSONObject("historyRef")?.let { manifest.put("agentHistory", JSONArray(get(BlobRef.parse(it)))) }
        manifest.optJSONObject("proposalRef")?.let { manifest.put("pendingProposal", get(BlobRef.parse(it))) }
        manifest.put("htmlCode", current).put("versions", versions)
        return checkNotNull(OrbitCodeApp.fromJson(manifest)) { "Proyecto remoto ilegible." }.also {
            check(it.id == project.id && it.versions.size == refs.length()) { "Manifiesto remoto inconsistente." }
        }
    }

    private suspend fun uploadFiles(files: Map<String, String>): JSONObject {
        val refs = JSONObject()
        for ((path, content) in files.toSortedMap()) {
            CodeProjectFiles.validatePath(path)
            refs.put(path, put(content).json())
        }
        return refs
    }

    private suspend fun downloadFiles(manifest: JSONObject) {
        val refs = manifest.optJSONObject("fileRefs") ?: return
        require(refs.length() < CodeProjectFiles.MAX_FILES)
        val files = JSONObject()
        for (path in refs.keys()) {
            CodeProjectFiles.validatePath(path)
            require(path != CodeProjectFiles.ENTRY)
            files.put(path, get(BlobRef.parse(refs.getJSONObject(path))))
        }
        manifest.put("files", files)
    }

    private suspend fun put(text: String): BlobRef {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val hash = codeStudioHash(bytes)
        val count = ((bytes.size.toLong() + CHUNK_BYTES - 1) / CHUNK_BYTES).coerceAtLeast(1).toInt()
        require(count <= MAX_CHUNKS) { "Contenido demasiado grande para sincronizar; el original permanece guardado localmente." }
        for (i in 0 until count) {
            val encoded = Base64.encodeToString(bytes.copyOfRange(i * CHUNK_BYTES, minOf(bytes.size, (i + 1) * CHUNK_BYTES)), Base64.NO_WRAP)
            val doc = project.collection("chunks").document("${hash}_$i")
            val existing = doc.get(Source.SERVER).await()
            if (existing.exists()) {
                check(existing.getString("payload") == encoded) { "Conflicto de integridad en almacenamiento remoto." }
            } else {
                doc.set(mapOf("payload" to encoded)).await()
            }
        }
        return BlobRef(hash, count)
    }

    private suspend fun get(ref: BlobRef): String {
        val buffer = java.io.ByteArrayOutputStream()
        for (i in 0 until ref.count) {
            val doc = project.collection("chunks").document("${ref.hash}_$i").get().await()
            val chunk = Base64.decode(checkNotNull(doc.getString("payload")) { "Falta contenido remoto." }, Base64.NO_WRAP)
            check(chunk.size <= CHUNK_BYTES)
            buffer.write(chunk)
        }
        val bytes = buffer.toByteArray()
        check(codeStudioHash(bytes) == ref.hash) { "Hash remoto incorrecto." }
        return bytes.toString(Charsets.UTF_8)
    }

    companion object {
        private const val CHUNK_BYTES = 180_000
        private const val MAX_CHUNKS = 128
    }
}
