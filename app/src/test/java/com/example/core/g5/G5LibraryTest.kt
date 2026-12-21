package com.example.core.g5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class G5LibraryTest {
    @Test fun catalogHasUniqueIdsAndPublicSources() {
        val profiles = G5Library.profiles
        assertTrue(profiles.isNotEmpty())
        assertEquals(profiles.size, profiles.map { it.id }.distinct().size)
        assertTrue(profiles.all { it.source.startsWith("https://github.com/") && it.source.contains("/blob/") })
        assertEquals("deepseek/deepseek-v4.1-flash-1214", G5Library.DEFAULT_MODEL)
    }
}
