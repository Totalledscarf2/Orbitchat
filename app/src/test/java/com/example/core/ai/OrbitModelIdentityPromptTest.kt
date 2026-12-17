package com.example.core.ai

import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitModelIdentityPromptTest {
    @Test
    fun preservesBasePromptAndIdentifiesRequestedModel() {
        val prompt = orbitModelIdentityPrompt("Responde en español.", "anthropic/claude-example", "Claude Example")
        assertTrue(prompt.startsWith("Responde en español."))
        assertTrue(prompt.contains("Claude Example (model ID: anthropic/claude-example)"))
        assertTrue(prompt.contains("through Orbit"))
    }

    @Test
    fun automaticRouterDoesNotInventUnderlyingModel() {
        val prompt = orbitModelIdentityPrompt(null, "openrouter/auto", "Auto")
        assertTrue(prompt.contains("exact underlying model is not known"))
        assertTrue(prompt.contains("Do not guess"))
    }
}
