package com.example.atelier

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AtelierEmpireTest {
    @Test fun portablePackageRemovesPrivatePathsAndCreatesNewIdentity() {
        val original = newAtelierPackage().copy(customWallpaperUri = "file:///private/art.jpg", heroDrawableKey = "private")
        val raw = AtelierPortable.encode(original)
        assertFalse(raw.contains("file:///private"))
        val imported = requireNotNull(AtelierPortable.decode(raw))
        assertNotEquals(original.id, imported.id)
        assertEquals(original.colors, imported.colors)
        assertTrue(imported.customWallpaperUri.isEmpty())
        assertTrue(imported.heroDrawableKey.isEmpty())
    }

    @Test fun rejectsInvalidOrOversizedPackages() {
        assertNull(AtelierPortable.decode("{}"))
        assertNull(AtelierPortable.decode("x".repeat(90001)))
        assertNull(AtelierPortable.decode("not json"))
    }

    @Test fun cssAndHandoffContainSafeTokens() {
        val pkg = newAtelierPackage().let { it.copy(colors = it.colors.copy(primaryHex = "red; bad")) }
        assertFalse(AtelierPortable.css(pkg).contains("bad"))
        assertTrue(AtelierPortable.workflow(pkg).contains("orbit.atelier.handoff"))
    }

    @Test fun collectionsRoundTrip() {
        val value = AtelierCollection(setOf("a", "b"), mapOf("a" to "Retro"))
        assertEquals(value, AtelierCollection.decode(value.encode()))
    }
}
