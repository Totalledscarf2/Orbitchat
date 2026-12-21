package com.example.core.g5

import com.example.core.network.AiModelDescriptor
import org.junit.Assert.*
import org.junit.Test

class G5AdvancedTest {
    private fun model(id: String, price: Double = 1.0) = AiModelDescriptor(
        id, id, "openrouter", "", 32000, price, price, false, false, true, "text->text"
    )

    @Test fun routingRequiresOptInAndBudget() {
        val base = model("base")
        val alternate = model("alternate")
        val settings = G5Behavior(secondaryId = "alternate", adaptive = true, budgetUsd = 0.1)
        assertEquals(base, g5Route(base, listOf(alternate), settings.copy(adaptive = false), "x".repeat(1300), 1300, 512))
        assertEquals(base, g5Route(base, listOf(alternate), settings.copy(budgetUsd = 0.000001), "x".repeat(1300), 1300, 512))
        assertEquals(alternate, g5Route(base, listOf(alternate), settings, "x".repeat(1300), 1300, 512))
    }

    @Test fun unknownPriceAndContextOverflowAreRejected() {
        assertNull(g5EstimatedCost(model("unknown", -1.0), 100, 512))
        assertNull(g5EstimatedCost(model("small").copy(contextLength = 256), 100, 512))
    }

    @Test fun localUrlRejectsPublicHostsAndCredentials() {
        assertEquals("http://127.0.0.1:11434/v1", G5LocalClient.validateUrl("http://127.0.0.1:11434"))
        assertEquals("http://192.168.1.4:8080/v1", G5LocalClient.validateUrl("http://192.168.1.4:8080/v1"))
        for (url in listOf("https://example.com/v1", "http://user@localhost/v1")) {
            try { G5LocalClient.validateUrl(url); fail("Expected invalid URL") }
            catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun styleAndSourceAreCombined() {
        val result = composeG5Behavior("Perfil", G5Behavior(tone = "Breve"))
        assertTrue(result.contains("Perfil"))
        assertTrue(result.contains("Breve"))
    }
}
