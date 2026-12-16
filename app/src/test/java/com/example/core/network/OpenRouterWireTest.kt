package com.example.core.network

import java.io.IOException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class OpenRouterWireTest {
    private fun stream(text: String, onPartial: (String) -> Unit = {}): OpenRouterCompletion =
        text.trimIndent().reader().buffered().use { reader -> OpenRouterWire.parseStream(reader::readLine, onPartial) }

    @Test
    fun stitchesToolArgumentsAndKeepsReasoningDetails() {
        val response = stream("""
            data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"abc","type":"function","function":{"name":"tavily_search","arguments":"{\"query\":"}}],"reasoning_details":[{"index":0,"type":"reasoning.text","text":"a"}]}}]}

            data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"\"Orbit\"}"}}],"reasoning_details":[{"index":0,"text":"b"}]},"finish_reason":"tool_calls"}]}

            data: [DONE]
        """)
        val message = requireNotNull(response.message)
        val call = message.getJSONArray("tool_calls").getJSONObject(0)
        assertEquals("abc", call.getString("id"))
        assertEquals("{\"query\":\"Orbit\"}", call.getJSONObject("function").getString("arguments"))
        assertEquals("ab", message.getJSONArray("reasoning_details").getJSONObject(0).getString("text"))
    }

    @Test
    fun publishesCumulativeTextAndParsesFinalUsage() {
        val partials = mutableListOf<String>()
        val result = stream("""
            : OPENROUTER PROCESSING

            data: {"choices":[{"delta":{"content":"Hola"}}]}

            data: {"choices":[{"delta":{"content":" ORBIT"},"finish_reason":"stop"}]}

            data: {"choices":[],"usage":{"prompt_tokens":12,"completion_tokens":2,"cost":0.00035}}

            data: [DONE]
        """) { partials.add(it) }
        assertEquals(listOf("Hola", "Hola ORBIT"), partials)
        assertEquals("Hola ORBIT", result.content)
        assertEquals(12, result.promptTokens)
        assertEquals(2, result.completionTokens)
        assertEquals(0.00035, result.reportedCostUsd!!, 0.000000001)
    }

    @Test
    fun reportsJsonAndMidStreamProviderErrors() {
        val json = """{"choices":[{"finish_reason":"error","error":{"message":"Proveedor no disponible"}}]}"""
        val failure = assertThrows(OpenRouterRequestException::class.java) { OpenRouterWire.parseJson(json) }
        assertEquals("Proveedor no disponible", failure.message)
        val partial = mutableListOf<String>()
        val mid = assertThrows(OpenRouterRequestException::class.java) {
            stream("""
                data: {"choices":[{"delta":{"content":"Texto parcial"}}]}

                data: {"error":{"message":"Se perdió la conexión"}}
            """) { partial.add(it) }
        }
        assertEquals("Se perdió la conexión", mid.message)
        assertEquals(listOf("Texto parcial"), partial)
    }

    @Test
    fun doesNotTreatAbruptEndAsAnAnswer() {
        assertThrows(OpenRouterRequestException::class.java) {
            stream("""data: {"choices":[{"delta":{"content":"Texto sin terminar"}}]}""")
        }
    }

    @Test
    fun usesRetryAfterForRateLimits() {
        val failure = OpenRouterWire.httpFailure(429, """{"error":{"message":"Limit"}}""", "15")
        assertTrue(failure.message.orEmpty().contains("15 s"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun cancellingCoroutineCancelsActualCall() = runTest {
        val request = Request.Builder().url("https://example.invalid/").build()
        val call = HangingCall(request)
        val factory = object : Call.Factory {
            override fun newCall(request: Request): Call = call
        }
        val job = launch {
            factory.awaitOpenRouterResponse(request) { _, _ -> error("No response should arrive") }
        }
        runCurrent()
        assertTrue(call.isExecuted())
        assertFalse(call.isCanceled())
        job.cancelAndJoin()
        assertTrue(call.isCanceled())
    }

    private class HangingCall(private val req: Request) : Call {
        private var executed = false
        private var cancelled = false
        override fun request(): Request = req
        override fun execute(): Response = throw IOException("Synchronous transport is not expected")
        override fun enqueue(responseCallback: Callback) { executed = true }
        override fun cancel() { cancelled = true }
        override fun isExecuted(): Boolean = executed
        override fun isCanceled(): Boolean = cancelled
        override fun timeout(): Timeout = Timeout.NONE
        override fun clone(): Call = HangingCall(req)
    }
}
