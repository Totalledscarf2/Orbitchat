package com.example.core.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class GeminiModelWireTest {
    @Test
    fun selectedModelIsPartOfBothRequestPaths() {
        val hydrogen = GeminiModelWire.generationUrl("gemini-4-hydrogen", streaming = false)
        val flash = GeminiModelWire.generationUrl("models/gemini-3.8-flash", streaming = true)
        assertEquals("gemini-4-hydrogen:generateContent", hydrogen.pathSegments.last())
        assertNull(hydrogen.queryParameter("alt"))
        assertEquals("gemini-3.8-flash:streamGenerateContent", flash.pathSegments.last())
        assertEquals("sse", flash.queryParameter("alt"))
    }

    @Test
    fun oldAliasesAndUnsafePathSegmentsCannotBecomeRequests() {
        for (id in listOf("gemini-2.0-flash", "gemini-2.5-flash", "gemini-flash-latest", "gemini-4-hydrogen/next", "")) {
            assertThrows(IllegalArgumentException::class.java) {
                GeminiModelWire.generationUrl(id, streaming = false)
            }
        }
    }

    @Test
    fun doesNotClaimHydrogenServedAFlashResponse() {
        GeminiModelWire.checkServingModel("gemini-4-hydrogen", "models/gemini-4-hydrogen-001")
        val err = assertThrows(IllegalStateException::class.java) {
            GeminiModelWire.content(JSONObject("""{"modelVersion":"gemini-3.8-flash","candidates":[]}"""), "gemini-4-hydrogen")
        }
        assertTrue(err.message.orEmpty().contains("gemini-3.8-flash"))
        assertTrue(err.message.orEmpty().contains("gemini-4-hydrogen"))
    }

    @Test
    fun googleErrorsNameTheSelectedModelWithoutSuggestingSilentFallback() {
        val error = GeminiModelWire.errorMessage("gemini-4-hydrogen", 404)
        assertTrue(error.contains("gemini-4-hydrogen"))
        assertFalse(error.contains("gemini-2.0"))
        assertTrue(error.contains("No cambié de modelo"))
    }

    @Test
    fun streamingChecksReturningModelAndKeepsOnlyVisibleText() {
        val payload = """
            : keepalive

            data: {"modelVersion":"gemini-4-hydrogen","candidates":[{"content":{"parts":[{"text":"oculto","thought":true},{"text":"Hola"}]}}]}

            data: {"candidates":[{"content":{"parts":[{"text":" ORBIT"}]},"finishReason":"STOP"}]}
        """.trimIndent()
        val partial = mutableListOf<String>()
        val answer = payload.reader().buffered().use { reader ->
            GeminiModelWire.readStream(reader::readLine, "gemini-4-hydrogen") { partial.add(it) }
        }
        assertEquals(listOf("Hola", "Hola ORBIT"), partial)
        assertEquals("Hola ORBIT", answer)
    }
}
