package com.example.core.network

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GitHubContentsClientTest {
    private val fakePat = "github_pat_" + "x".repeat(30)

    @Test fun privateReadUsesOnlyFixedGithubApi() {
        val request = githubHtmlRequest("example/project", "site/a # b.html", "feature/one", fakePat)
        assertEquals("https", request.url.scheme)
        assertEquals("api.github.com", request.url.host)
        assertEquals("GET", request.method)
        assertEquals("feature/one", request.url.queryParameter("ref"))
        assertEquals("a # b.html", request.url.pathSegments.last())
        assertEquals("Bearer $fakePat", request.header("Authorization"))
        assertFalse(request.url.toString().contains(fakePat))
    }

    @Test fun publicReadHasNoAuthorizationAndBadPathIsRejected() {
        assertFalse(isValidGitHubToken("ghp_" + "x".repeat(30)))
        assertNull(githubHtmlRequest("example/project", "index.html", "", "").header("Authorization"))
        for (path in listOf("../index.html", "/index.html", "keys.json")) {
            assertThrows(IllegalArgumentException::class.java) { githubHtmlRequest("example/project", path, "", fakePat) }
        }
        assertThrows(IllegalArgumentException::class.java) { githubHtmlRequest("https://other.example/project", "index.html", "", fakePat) }
    }

    @Test fun decodesFileAndRejectsNonFilesAndTruncatedContent() {
        val data = JSONObject("""{"type":"file","encoding":"base64","size":9,"content":"PGI+aGk8L2I+"}""")
        assertEquals("<b>hi</b>", decodeGitHubHtml(data))
        assertThrows(IllegalArgumentException::class.java) { decodeGitHubHtml(data.put("size", 30)) }
        assertThrows(IllegalArgumentException::class.java) { decodeGitHubHtml(data.put("type", "symlink")) }
    }
}
