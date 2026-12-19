package com.example.intelligence

import com.example.core.local.CodeProjectFiles
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class CodeStudioProjectTest {
    private val html = "<!DOCTYPE html><html><head><link rel='stylesheet' href='css/main.css'></head><body><script src='app.js'></script></body></html>"
    private val base = mapOf("index.html" to html, "css/main.css" to "body {color:red}", "app.js" to "console.log('ok')")
    private fun response(vararg ops: CodeFileOperation): String = JSONObject()
        .put("title","Example").put("summary","Change").put("plan",JSONArray(listOf("Review")))
        .put("operations",JSONArray(ops.map { it.json() })).toString()

    @Test fun selectiveApplyPreservesUnchangedFilesAndBase() {
        val p = CodeProposal.parse(response(
            CodeFileOperation("update","css/main.css","body {color:blue}"),
            CodeFileOperation("update","app.js","console.log('new')")
        ), base,"Example")
        val result = CodeProposal.apply(base, CodeProposal.decode(p.encode()), setOf("css/main.css"))
        assertEquals("body {color:blue}",result["css/main.css"])
        assertEquals(base["app.js"],result["app.js"])
        assertEquals(html,result["index.html"])
        assertEquals("body {color:red}",base["css/main.css"])
        assertTrue(codeStudioDiff(base["css/main.css"], result["css/main.css"]).contains("+body {color:blue}"))
    }

    @Test fun staleTruncatedAndUnsafeChangesAreRejected() {
        val p = CodeProposal.parse(response(CodeFileOperation("update","app.js","alert('new')")), base,"Example")
        assertTrue(runCatching { CodeProposal.apply(base + ("app.js" to "different"),p,setOf("app.js")) }.isFailure)
        assertTrue(runCatching { CodeProposal.parse(response(CodeFileOperation("delete","index.html")),base,"Example") }.isFailure)
        assertTrue(runCatching { CodeProposal.parse(response(CodeFileOperation("create","../x.js","bad")),base,"Example") }.isFailure)
        assertTrue(runCatching { CodeProposal.parse(response(CodeFileOperation("update","app.js","x")).dropLast(1),base,"Example") }.isFailure)
        assertTrue(runCatching { CodeProposal.parse(response(CodeFileOperation("create","APP.js","bad")),base,"Example") }.isFailure)
        assertTrue(runCatching { CodeProposal.parse(response(CodeFileOperation("update","app.js","x"), CodeFileOperation("delete","app.js")),base,"Example") }.isFailure)
    }

    @Test fun pathsSandboxViewportDiagnosticsAndAssetTypes() {
        val host="app-test.orbit.invalid"
        assertEquals("css/main.css",previewLocalPath("https",host,-1,"/css/main.css",host))
        assertNull(previewLocalPath("https","other.orbit.invalid",-1,"/index.html",host))
        assertNull(previewLocalPath("file",host,-1,"/index.html",host))
        assertNull(previewLocalPath("https",host,-1,"/%2e%2e/private.js",host))
        assertNull(previewLocalPath("https",host,-1,"/a/../private.js",host))
        val candidate=sandboxHtml(html,768)
        assertTrue(candidate.contains("width=768"))
        assertTrue(candidate.contains("Content-Security-Policy"))
        assertTrue(candidate.contains("connect-src 'self'"))
        assertEquals(html,base["index.html"])
        assertTrue(diagnoseCodeProject(base).isEmpty())
        assertTrue(diagnoseCodeProject(base - "app.js").any { it.message.contains("app.js") })
        assertTrue(diagnoseCodeProject(base + ("data.json" to "{invalid")).any { it.path == "data.json" })
        val png = byteArrayOf(137.toByte(),80,78,71,13,10,26,10,0)
        assertArrayEquals(png,CodeProjectFiles.bytesFor("assets/test.png",CodeProjectFiles.assetContent("assets/test.png",png)))
        assertTrue(runCatching { CodeProjectFiles.assetContent("assets/test.jpg",png) }.isFailure)
    }
}
