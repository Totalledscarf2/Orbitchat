package com.example.intelligence

import android.content.Context
import android.util.AtomicFile
import com.example.core.local.codeStudioHash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import org.json.JSONObject

/** Local-only workflow audit records. Account/project scoped, never exported or sent to GitHub. */
internal class CodeStudioRunStore(context: Context) {
    private val root=File(context.applicationContext.filesDir,"code_studio_runs_v1")
    private fun dir(scope: String)=File(root,codeStudioHash(scope))
    private fun file(scope: String,id: String): File {
        require(id.matches(Regex("[a-f0-9-]{36}")))
        return File(dir(scope),"$id.json")
    }

    suspend fun save(scope: String,run: CodeWorkflowRun)=withContext(Dispatchers.IO) {
        lock.withLock { write(scope,run) }
    }

    private fun write(scope: String,run: CodeWorkflowRun) {
        val path=file(scope,run.id)
        check(path.parentFile?.mkdirs()==true || path.parentFile?.isDirectory==true)
        val bytes=run.json().toString().toByteArray(Charsets.UTF_8)
        require(bytes.size<=24_000_000) { "Registro de ejecución demasiado grande." }
        val atomic=AtomicFile(path)
        val stream=atomic.startWrite()
        try { stream.write(bytes); atomic.finishWrite(stream) }
        catch(e: Throwable) { atomic.failWrite(stream); throw e }
    }

    suspend fun latest(scope: String): CodeWorkflowRun?=withContext(Dispatchers.IO) {
        lock.withLock {
            val path=dir(scope).listFiles { file -> file.name.matches(Regex("[a-f0-9-]{36}\\.json")) }?.maxByOrNull { it.lastModified() } ?: return@withLock null
            val run=CodeWorkflowRun.parse(JSONObject(AtomicFile(path).readFully().toString(Charsets.UTF_8)))
            if(run.status=="running") {
                val interrupted=run.copy(status="interrupted",steps=run.steps.map {
                    if(it.status in setOf("running","validating")) it.copy(status="interrupted",error="El proceso anterior terminó.") else it
                },unknownUsageCalls=run.unknownUsageCalls+if(run.steps.any{it.status=="running"})1 else 0,
                    unknownCostCalls=run.unknownCostCalls+if(run.steps.any{it.status=="running"})1 else 0,
                    error="Ejecución interrumpida. Reintenta explícitamente.",modified=System.currentTimeMillis())
                write(scope,interrupted)
                interrupted
            } else run
        }
    }
    companion object { private val lock=Mutex() }
}
