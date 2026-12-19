package com.example.intelligence

import com.example.core.firebase.IntelligenceMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatHistoryBudgetTest {
    @Test fun largeContextKeepsMoreThanTwelveMessages() {
        val history = (1..30).map { (if (it % 2 == 1) "user" else "assistant") to "Turn $it" }
        assertEquals(history, budgetHistory(history, 32768, 1024, 200, 0))
    }

    @Test fun neverStartsFromAnOrphanAssistant() {
        val history = listOf("user" to "é".repeat(7000), "assistant" to "A",
            "user" to "Newest question", "assistant" to "Latest answer")
        assertEquals(history.takeLast(2), budgetHistory(history, 4096, 1000, 200, 0))
        assertTrue(budgetHistory(history, 4096, 1000, 200, 2).isEmpty())
    }

    @Test fun succeedsByReplacingOnlyTheOriginalAssistant() {
        val user = IntelligenceMessage(id = "u", role = "user", content = "Pregunta")
        val old = IntelligenceMessage(id = "a", role = "assistant", content = "Anterior")
        val next = old.copy(id = "a2", content = "Nueva")
        val original = listOf(user, old)
        assertEquals(listOf(user, next), replaceOrAppendAssistant(original, old.id, next))
        assertEquals(listOf(user, old), original)
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsReplacementOfAnUnknownOrNonAssistantMessage() {
        val user = IntelligenceMessage(id = "u", role = "user", content = "Pregunta")
        replaceOrAppendAssistant(listOf(user), user.id,
            IntelligenceMessage(id = "a", role = "assistant", content = "Nueva"))
    }
}
