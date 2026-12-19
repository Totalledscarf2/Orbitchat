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
        val saver = WorkflowSaverStyle(WorkflowSaverMotif.FILM, 0.6, 8)
        val original = newAtelierPackage().copy(customWallpaperUri = "file:///private/art.jpg",
            heroDrawableKey = "private", workflowSaver = saver)
        val raw = AtelierPortable.encode(original)
        assertFalse(raw.contains("file:///private"))
        val imported = requireNotNull(AtelierPortable.decode(raw))
        assertNotEquals(original.id, imported.id)
        assertEquals(original.colors, imported.colors)
        assertEquals(saver, imported.workflowSaver)
        assertTrue(imported.customWallpaperUri.isEmpty())
        assertTrue(imported.heroDrawableKey.isEmpty())
    }

    @Test fun rejectsInvalidOrOversizedPackages() {
        assertNull(AtelierPortable.decode("{}"))
        assertNull(AtelierPortable.decode("x".repeat(90001)))
        assertNull(AtelierPortable.decode("not json"))
        val future = org.json.JSONObject(AtelierPortable.encode(newAtelierPackage()))
            .put("schemaVersion", AESTHETIC_PACKAGE_SCHEMA_VERSION + 1)
        assertNull(AtelierPortable.decode(future.toString()))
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
