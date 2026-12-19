package com.example.intelligence

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.OrbitModelExecutor
import com.example.core.ai.OrbitModelResult
import com.example.core.local.CodeProjectFiles
import com.example.core.network.AiModelDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=android.app.Application::class)
class CodeStudioProTest {
    private val files=mapOf("index.html" to "<!DOCTYPE html><html><head><link rel='stylesheet' href='/css/main.css'></head><body>Orbit</body></html>","css/main.css" to "body {color: red}")
    private fun archive(entries: Map<String,ByteArray>): ByteArray=ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> entries.forEach { (path,bytes) -> zip.putNextEntry(ZipEntry(path));zip.write(bytes);zip.closeEntry() } }
    }.toByteArray()
    @Test fun zipRoundTripPwaAndTraversal() {
        val out=ByteArrayOutputStream()
        CodeStudioArchive.write(out,"Example",files,false)
        val result=CodeStudioArchive.read(ByteArrayInputStream(out.toByteArray()),"Fallback")
        assertEquals(files,result.files)
        assertEquals("Example",result.title)
        val pwa=CodeStudioArchive.pwaFiles("Example",files)
        assertTrue(pwa.getValue("index.html").contains("orbit-pwa/manifest.json"))
        assertTrue(pwa.getValue("index.html").contains("href='css/main.css'"))
        assertTrue(pwa.getValue("orbit-sw.js").contains("cache.addAll"))
        assertTrue(CodeProjectFiles.bytesFor("orbit-pwa/icon-512.png",pwa.getValue("orbit-pwa/icon-512.png")).size>100)
        val bad=archive(mapOf("../secret.js" to byteArrayOf(1)))
        assertTrue(runCatching { CodeStudioArchive.read(ByteArrayInputStream(bad),"bad") }.isFailure)
        val bomb=archive(mapOf("index.html" to ByteArray(CodeProjectFiles.MAX_FILE_BYTES+1)))
        assertTrue(runCatching { CodeStudioArchive.read(ByteArrayInputStream(bomb),"bad") }.isFailure)
        assertTrue(runCatching { validateExport(files+("token.js" to ("ghp_"+"a".repeat(40)))) }.isFailure)
    }

    @Test fun githubPreviewNeverDeletesRemoteFiles() {
        val changes=gitFileChanges(files + ("remote.js" to "keep"),files+("css/main.css" to "blue"))
        assertEquals(listOf("css/main.css"),changes.map{it.path})
        assertEquals("Actualizar",changes.single().kind)
        assertTrue(runCatching { validateGitBranch("../main") }.isFailure)
        assertTrue(runCatching { GitTarget("example/other","main","../").checked() }.isFailure)
    }

    private fun model(id:String)=AiModelDescriptor(id,id,"openrouter","",100000,1.0,2.0,false,false,false,"text->text")
    private fun run(budget:Long=50000)=CodeWorkflowRun(baseHash=CodeProjectFiles.snapshotHash(files),instruction="Change color",projectInstructions="",
        contextPaths=files.keys,steps=CODE_ROLES.mapIndexed{i,role->CodeWorkflowStep(role,"m$i",1024)},budget=budget,temperature=.2)
    private fun patch()=JSONObject().put("title","example").put("summary","blue").put("plan",JSONArray(listOf("change CSS")))
        .put("operations",JSONArray(listOf(CodeFileOperation("update","css/main.css","body {color:blue}").json()))).toString()
    @Test fun rolesReviewRetryAndNoAutomaticMutation()=runBlocking {
        val calls=mutableListOf<String>()
        var fail=true
        val executor=OrbitModelExecutor { req,_ ->
            calls.add(req.model.id)
            val text=when(req.model.id){
                "m0"->"""{"plan":["edit CSS"],"summary":"change color"}"""
                "m1"->if(fail) "{truncated" else patch()
                else->"""{"approved":true,"notes":"Reviewed static change."}"""
            }
            OrbitModelResult(text,req.model.id,req.model.id,100,false,.0001,10)
        }
        val workflow=CodeStudioWorkflow(executor)
        var last:CodeWorkflowRun?=null
        val failed=workflow.run(run(),files,{ id -> model(id) },{last=it},{},"Example")
        assertEquals("failed",failed.status)
        assertEquals(listOf("m0","m1"),calls)
        assertEquals(200L,failed.used)
        assertEquals("succeeded",failed.steps[0].status)
        fail=false
        val ready=workflow.run(failed,files,{ id -> model(id) },{last=it},{},"Example")
        assertEquals(listOf("m0","m1","m1","m2"),calls)
        assertEquals(400L,ready.used)
        assertEquals("ready",ready.status)
        assertEquals(ready,last)
        assertEquals("body {color: red}",files.getValue("css/main.css"))
        val patch=workflow.approvedProposal(ready,files,"Example")
        assertEquals("body {color:blue}",CodeProposal.apply(files,patch,setOf("css/main.css"))["css/main.css"])
        assertTrue(runCatching{workflow.approvedProposal(ready,files+("css/main.css" to "other"),"Example")}.isFailure)
    }
    @Test fun cancellationAndInterruptedPersistence()=runBlocking {
        val executor=OrbitModelExecutor { _,_ -> throw CancellationException("cancel") }
        var stored:CodeWorkflowRun?=null
        assertTrue(runCatching{CodeStudioWorkflow(executor).run(run(),files,{ id -> model(id) },{stored=it},{},"Example")}.isFailure)
        assertEquals("cancelled",stored?.status)
        val scope=java.util.UUID.randomUUID().toString()
        val store=CodeStudioRunStore(ApplicationProvider.getApplicationContext<Context>())
        val initial=run().copy(status="running",steps=run().steps.mapIndexed { i,step -> if(i==0) step.copy(status="running") else step })
        store.save(scope,initial)
        val restored=store.latest(scope)
        assertEquals("interrupted",restored?.status)
        assertEquals("interrupted",restored?.steps?.first()?.status)
        assertEquals(1,restored?.unknownUsageCalls)
        assertNull(store.latest(scope+"other"))
    }
}
