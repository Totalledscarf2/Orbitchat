package com.example.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeStudioEditorSupportTest {
    @Test fun findsNonOverlappingLiteralMatches() {
        assertEquals(listOf(0, 4), codeStudioMatchOffsets("abc abc", "abc"))
        assertEquals(listOf(0, 2), codeStudioMatchOffsets("aaaa", "aa"))
        assertEquals(emptyList<Int>(), codeStudioMatchOffsets("abc", ""))
    }

    @Test fun checksForCompleteHtmlDocument() {
        assertTrue(isCompleteCodeStudioHtml("<!DOCTYPE html><html><body>OK</body></html>"))
        assertTrue(isCompleteCodeStudioHtml("<HTML lang='es'></HTML>\n"))
        assertFalse(isCompleteCodeStudioHtml("<html><body>partial"))
        assertFalse(isCompleteCodeStudioHtml("<div>fragment</div>"))
    }
}
