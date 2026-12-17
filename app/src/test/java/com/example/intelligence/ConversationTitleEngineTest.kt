package com.example.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationTitleEngineTest {
    @Test fun preservesSpanishAndRemovesMarkdown() {
        assertEquals("Ideas para un póster", normalizeConversationTitle("**Ideas para un póster**"))
    }
    @Test fun rejectsEmptyAndMissingResponse() {
        assertNull(normalizeConversationTitle("  "))
        assertNull(normalizeConversationTitle("El modelo no generó texto."))
    }
    @Test fun boundsLength() {
        assertEquals("Uno dos tres cuatro cinco seis", normalizeConversationTitle("Uno dos tres cuatro cinco seis siete"))
    }
}
