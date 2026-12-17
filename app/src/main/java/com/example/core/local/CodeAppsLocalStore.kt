package com.example.core.local

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import java.io.File
import java.security.MessageDigest
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject

internal val Context.codeAppsDataStore by preferencesDataStore(name = "orbit_code_apps_local_store")

data class OrbitCodeAppVersion(
    val versionNumber: Int,
    val prompt: String,
    val summary: String,
    val htmlCode: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val requestedModelId: String? = null,
    val resolvedModelId: String? = null,
    val usageTokens: Long? = null,
    val tokensEstimated: Boolean = false,
    val estimatedCostUsd: Double? = null,
    val elapsedMillis: Long? = null,
    val files: Map<String, String> = emptyMap()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("versionNumber", versionNumber)
        put("prompt", prompt)
        put("summary", summary)
        put("htmlCode", htmlCode)
        put("timestampMillis", timestampMillis)
        put("requestedModelId", requestedModelId)
        put("resolvedModelId", resolvedModelId)
        put("usageTokens", usageTokens)
        put("tokensEstimated", tokensEstimated)
        put("estimatedCostUsd", estimatedCostUsd)
        put("elapsedMillis", elapsedMillis)
        if (files.isNotEmpty()) put("files", CodeProjectFiles.asJson(files))
    }

    companion object {
        fun fromJson(o: JSONObject?): OrbitCodeAppVersion? {
            if (o == null) return null
            val html = o.optString("htmlCode")
            if (html.isBlank()) return null
            return OrbitCodeAppVersion(
                versionNumber = o.optInt("versionNumber", 1).coerceAtLeast(1),
                prompt = o.optString("prompt", ""),
                summary = o.optString("summary", ""),
                htmlCode = html,
                timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                requestedModelId = o.optString("requestedModelId").takeIf { it.isNotBlank() },
                resolvedModelId = o.optString("resolvedModelId").takeIf { it.isNotBlank() },
                usageTokens = if (o.has("usageTokens") && !o.isNull("usageTokens")) o.optLong("usageTokens") else null,
                tokensEstimated = o.optBoolean("tokensEstimated"),
                estimatedCostUsd = if (o.has("estimatedCostUsd") && !o.isNull("estimatedCostUsd")) o.optDouble("estimatedCostUsd").takeIf { it.isFinite() } else null,
                elapsedMillis = if (o.has("elapsedMillis") && !o.isNull("elapsedMillis")) o.optLong("elapsedMillis") else null,
                files = CodeProjectFiles.fromJson(o.optJSONObject("files"))
            )
        }
    }
}

data class CodeAgentTurn(val role: String, val text: String, val timestamp: Long = System.currentTimeMillis()) {
    fun toJson() = JSONObject().put("role", role).put("text", text).put("timestamp", timestamp)
    companion object {
        fun fromJson(o: JSONObject) = CodeAgentTurn(o.getString("role"), o.getString("text"), o.getLong("timestamp"))
    }
}

data class OrbitCodeApp(
    val id: String,
    val title: String,
    val description: String,
    val htmlCode: String,
    val modelId: String,
    val modelName: String,
    val aestheticName: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val versions: List<OrbitCodeAppVersion> = emptyList(),
    val files: Map<String, String> = emptyMap(),
    val agentHistory: List<CodeAgentTurn> = emptyList(),
    val agentInstructions: String = "",
    val pendingProposal: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("description", description)
        put("htmlCode", htmlCode)
        put("modelId", modelId)
        put("modelName", modelName)
        put("aestheticName", aestheticName)
        put("createdAtMillis", createdAtMillis)
        put("updatedAtMillis", updatedAtMillis)
        put("versions", JSONArray(versions.map { it.toJson() }))
        if (files.isNotEmpty()) put("files", CodeProjectFiles.asJson(files))
        if (agentHistory.isNotEmpty()) put("agentHistory", JSONArray(agentHistory.map { it.toJson() }))
        if (agentInstructions.isNotEmpty()) put("agentInstructions", agentInstructions)
        if (pendingProposal != null) put("pendingProposal", pendingProposal)
    }

    companion object {
        fun fromJson(o: JSONObject?): OrbitCodeApp? {
            if (o == null) return null
            val id = o.optString("id")
            val html = o.optString("htmlCode")
            if (id.isBlank() || html.isBlank()) return null
            val vArr = o.optJSONArray("versions")
            val parsedVersions = if (vArr != null) {
                (0 until vArr.length()).mapNotNull { i ->
                    OrbitCodeAppVersion.fromJson(vArr.optJSONObject(i))
                }
            } else emptyList()
            return OrbitCodeApp(
                id = id,
                title = o.optString("title", "App sin título").ifBlank { "App sin título" },
                description = o.optString("description", ""),
                htmlCode = html,
                modelId = o.optString("modelId", "gemini-4-hydrogen"),
                modelName = o.optString("modelName", "Gemini 4 Hydrogen"),
                aestheticName = o.optString("aestheticName", "ORBIT"),
                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis()),
                versions = parsedVersions,
                files = CodeProjectFiles.fromJson(o.optJSONObject("files")),
                agentHistory = o.optJSONArray("agentHistory")?.let { a ->
                    (0 until a.length()).map { CodeAgentTurn.fromJson(a.getJSONObject(it)) }
                }.orEmpty(),
                agentInstructions = o.optString("agentInstructions", ""),
                pendingProposal = o.optString("pendingProposal").takeIf { it.isNotEmpty() }
            )
        }
    }
}

/** Account scopes are explicit; old unowned data is recoverable only in guest mode. */
data class CodeLocalRecord(val app: OrbitCodeApp, val baseToken: String?, val pending: Boolean, val deleted: Boolean)

fun codeStudioHash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
    .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }

fun codeStudioHash(text: String): String = codeStudioHash(text.toByteArray(Charsets.UTF_8))

class CodeAppsLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy { CodeStudioDatabase.get(appContext) }
    private val dao get() = database.dao()
    private val root = File(appContext.filesDir, "code_studio_v1")
    private val keyAppsJson = stringPreferencesKey("orbit_code_apps_json")

    // Keep legacy API guest-only for callers outside Code Studio.
    val appsFlow: Flow<List<OrbitCodeApp>> get() = observeRecords(null).map { rows -> rows.filterNot { it.deleted }.map { it.app } }
    private fun owner(uid: String?) = if (uid.isNullOrBlank()) "guest" else "account:$uid"
    private fun blobs(scope: String) = File(root, "owners/${codeStudioHash(scope)}/blobs")

    fun observeRecords(uid: String?): Flow<List<CodeLocalRecord>> = flow {
        ensureMigrated()
        val scope = owner(uid)
        emitAll(dao.observeProjects(scope).map {
            // Re-read metadata and revisions in one consistent transaction.
            withContext(Dispatchers.IO) {
                database.withTransaction { dao.projects(scope).map { row -> readRecord(row) } }
            }
        })
    }

    suspend fun records(uid: String?): List<CodeLocalRecord> = withContext(Dispatchers.IO) {
        ensureMigrated()
        database.withTransaction { dao.projects(owner(uid)).map { readRecord(it) } }
    }

    suspend fun upsertApp(app: OrbitCodeApp, uid: String? = null, expected: OrbitCodeApp? = null): Unit = withContext(Dispatchers.IO) {
        ensureMigrated()
        val scope = owner(uid)
        database.withTransaction {
            val old = dao.project(scope, app.id)
            if (expected != null) {
                check(old != null && !old.deleted && readRecord(old).app == expected) {
                    "El proyecto cambió mientras editabas. Vuelve a abrirlo antes de guardar."
                }
            }
            if (old != null) {
                val previous = readRecord(old).app
                check(!old.deleted && app.versions.take(previous.versions.size) == previous.versions) {
                    "El proyecto cambió mientras editabas. Vuelve a abrirlo antes de guardar."
                }
            }
            writeRecord(scope, app, old?.baseToken, !uid.isNullOrBlank(), false)
        }
    }

    suspend fun deleteApp(appId: String, uid: String? = null): Unit = withContext(Dispatchers.IO) {
        ensureMigrated()
        val scope = owner(uid)
        database.withTransaction {
            val old = dao.project(scope, appId) ?: return@withTransaction
            if (uid.isNullOrBlank()) dao.deleteProject(scope, appId)
            else writeRecord(scope, readRecord(old).app, old.baseToken, true, true)
        }
    }

    /** Cloud refresh never overwrites unsynced local edits or resurrects pending deletes. */
    suspend fun cacheRemote(uid: String, app: OrbitCodeApp, token: String): Unit = withContext(Dispatchers.IO) {
        ensureMigrated()
        val scope = owner(uid)
        database.withTransaction {
            val old = dao.project(scope, app.id)
            if (old?.pending != true && (old == null || (!old.deleted && old.baseToken != token && app.updatedAtMillis >= old.updatedAt))) {
                writeRecord(scope, app, token, false, false)
            }
        }
    }

    // Only an explicit tombstone based on our cached revision can delete it.
    suspend fun cacheTombstone(uid: String, id: String, previousToken: String?): Unit = withContext(Dispatchers.IO) {
        ensureMigrated()
        val scope = owner(uid)
        database.withTransaction {
            val old = dao.project(scope, id)
            if (old != null && !old.pending && old.baseToken == previousToken) {
                writeRecord(scope, readRecord(old).app, "v2:deleted", false, true)
            }
        }
    }

    /** Only acknowledge the exact snapshot sent; later edits remain pending. */
    suspend fun acknowledge(uid: String, sent: CodeLocalRecord, token: String?): Unit = withContext(Dispatchers.IO) {
        ensureMigrated()
        val scope = owner(uid)
        database.withTransaction {
            val row = dao.project(scope, sent.app.id) ?: return@withTransaction
            val current = readRecord(row)
            if (current == sent) {
                if (sent.deleted) writeRecord(scope, sent.app, "v2:deleted", false, true)
                else writeRecord(scope, sent.app, token, false, false)
            } else if (current.baseToken == sent.baseToken) {
                writeRecord(scope, current.app, token, true, current.deleted)
            }
        }
    }

    private suspend fun ensureMigrated() = withContext(Dispatchers.IO) {
        migrationLock.withLock {
            if (dao.migration("legacy_json_v1") != null) return@withLock
            val raw = appContext.codeAppsDataStore.data.first()[keyAppsJson].orEmpty()
            val backup = File(root, "legacy_backup.json")
            writeAtomic(backup, raw.toByteArray(Charsets.UTF_8))
            check(codeStudioHash(backup.readBytes()) == codeStudioHash(raw)) { "Respaldo de Code Studio no verificable." }
            // Do not silently discard malformed entries; retain the source and retry on next start.
            val apps = parseLegacy(raw)
            database.withTransaction {
                apps.forEach { app ->
                    check(dao.project("guest", app.id) == null) { "ID duplicado en migración: ${app.id}" }
                    writeRecord("guest", app, null, false, false)
                    check(readRecord(checkNotNull(dao.project("guest", app.id))).app == app) { "Falló la verificación de ${app.id}" }
                }
                dao.markMigration(CodeMigrationRow("legacy_json_v1", codeStudioHash(raw)))
            }
        }
    }

    private suspend fun writeRecord(scope: String, app: OrbitCodeApp, token: String?, pending: Boolean, deleted: Boolean) {
        require(app.htmlCode.isNotBlank()) { "Código vacío." }
        val htmlHash = putBlob(scope, app.htmlCode)
        // Store supplementary files and large conversation/proposal bodies outside Room rows.
        val metadata = app.copy(files = emptyMap(), versions = emptyList(), agentHistory = emptyList(), pendingProposal = null)
            .toJson().apply {
                remove("htmlCode"); remove("versions")
                if (app.files.isNotEmpty()) put("fileHashes", fileHashes(scope, app.files))
                if (app.agentHistory.isNotEmpty()) put("historyHash", putBlob(scope, JSONArray(app.agentHistory.map { it.toJson() }).toString()))
                app.pendingProposal?.let { put("proposalHash", putBlob(scope, it)) }
            }
        val revisions = app.versions.mapIndexed { index, v ->
            CodeRevisionRow(scope, app.id, index, v.copy(htmlCode = "", files = emptyMap()).toJson().apply {
                remove("htmlCode")
                if (v.files.isNotEmpty()) put("fileHashes", fileHashes(scope, v.files))
            }.toString(), putBlob(scope, v.htmlCode))
        }
        dao.putProject(CodeProjectRow(scope, app.id, metadata.toString(), htmlHash, app.updatedAtMillis, token, pending, deleted))
        dao.clearRevisions(scope, app.id)
        if (revisions.isNotEmpty()) dao.putRevisions(revisions)
    }

    private suspend fun readRecord(row: CodeProjectRow): CodeLocalRecord {
        val meta = JSONObject(row.metadataJson).put("htmlCode", readBlob(row.owner, row.htmlHash))
        restoreFileHashes(row.owner, meta)
        meta.optString("historyHash").takeIf { it.isNotEmpty() }?.let { meta.put("agentHistory", JSONArray(readBlob(row.owner, it))) }
        meta.optString("proposalHash").takeIf { it.isNotEmpty() }?.let { meta.put("pendingProposal", readBlob(row.owner, it)) }
        val revisions = dao.revisions(row.owner, row.id).map { v ->
            JSONObject(v.metadataJson).put("htmlCode", readBlob(row.owner, v.htmlHash)).also { restoreFileHashes(row.owner, it) }
        }
        meta.put("versions", JSONArray(revisions))
        val app = checkNotNull(OrbitCodeApp.fromJson(meta)) { "Proyecto local ilegible: ${row.id}" }
        return CodeLocalRecord(app, row.baseToken, row.pending, row.deleted)
    }

    private fun fileHashes(scope: String, files: Map<String, String>): JSONObject = JSONObject().apply {
        files.toSortedMap().forEach { (path, content) ->
            CodeProjectFiles.validatePath(path)
            require(path != CodeProjectFiles.ENTRY)
            put(path, putBlob(scope, content))
        }
    }

    private fun restoreFileHashes(scope: String, meta: JSONObject) {
        val hashes = meta.optJSONObject("fileHashes") ?: return
        val files = JSONObject()
        hashes.keys().forEach { path ->
            CodeProjectFiles.validatePath(path)
            files.put(path, readBlob(scope, hashes.getString(path)))
        }
        meta.put("files", files)
    }

    private fun putBlob(scope: String, html: String): String {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val hash = codeStudioHash(bytes)
        val file = File(blobs(scope), hash)
        if (!file.exists()) writeAtomic(file, bytes)
        check(codeStudioHash(file.readBytes()) == hash) { "Archivo local dañado: $hash" }
        return hash
    }

    private fun readBlob(scope: String, hash: String): String {
        check(hash.matches(Regex("[a-f0-9]{64}")))
        val bytes = AtomicFile(File(blobs(scope), hash)).readFully()
        check(codeStudioHash(bytes) == hash) { "Archivo local dañado: $hash" }
        return bytes.toString(Charsets.UTF_8)
    }

    private fun writeAtomic(file: File, bytes: ByteArray) {
        check(file.parentFile?.mkdirs() == true || file.parentFile?.isDirectory == true)
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try { stream.write(bytes); atomic.finishWrite(stream) }
        catch (error: Throwable) { atomic.failWrite(stream); throw error }
    }

    companion object {
        private val migrationLock = Mutex()
        internal fun parseLegacy(raw: String): List<OrbitCodeApp> {
            if (raw.isBlank()) return emptyList()
            val array = JSONArray(raw)
            val ids = mutableSetOf<String>()
            return (0 until array.length()).map { index ->
                val json = array.getJSONObject(index)
                val app = checkNotNull(OrbitCodeApp.fromJson(json)) { "Proyecto antiguo ilegible: $index" }
                check(ids.add(app.id)) { "ID antiguo duplicado: ${app.id}" }
                val versions = json.optJSONArray("versions")
                check(versions == null || versions.length() == app.versions.size) { "Revisión antigua ilegible: ${app.id}" }
                app
            }
        }
    }
}
