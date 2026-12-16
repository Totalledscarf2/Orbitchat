package com.example.intelligence

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatHistoryBudgetTest {
    @Test fun keepsQuestionAndExactInterruptedText() {
        val fragment = "Hola\n\n  código "
        val prompt = continuationPrompt("Pregunta", fragment)
        assertEquals("Pregunta", prompt.substringBefore("\n"))
        assertEquals(fragment, prompt.takeLast(fragment.length))
    }

    private val messages = List(40) { (if (it % 2 == 0) "user" else "assistant") to "turn $it" }

    @Test fun preservesMoreThanFourteen() {
        assertEquals(messages, budgetHistory(messages, 8192, 2048, 80, 0))
    }

    @Test fun reservesOutputAndMedia() {
        assertEquals(0, budgetHistory(messages, 4096, 2048, 80, 1).size)
    }

    @Test fun dropsIncompleteTurnAtBoundary() {
        val history = listOf("user" to "x".repeat(3000), "assistant" to "y") + messages.take(2)
        assertEquals(messages.take(2), budgetHistory(history, 2048, 1024, 0, 0))
    }
}
