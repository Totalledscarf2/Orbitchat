package com.example.atelier

import com.example.customization.OrbitPresetProfiles
import com.example.customization.OrbitThemeProfile
import com.example.customization.toAestheticPackage
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class WorkflowSaverStyleTest {
    @Test fun themeUsesItsOwnMotifWhenNoSaverIsStored() {
        assertEquals(WorkflowSaverMotif.BUBBLES, AestheticCatalog.frutigerAero.resolvedWorkflowSaver().motif)
        assertEquals(WorkflowSaverMotif.FILM, WorkflowSaverMotif.forPattern(BackgroundPattern.LOMO_LIGHT_LEAKS))
        assertEquals(WorkflowSaverMotif.QUADRANTS, WorkflowSaverMotif.forPattern(BackgroundPattern.FOUR_COLORS_QUADRANTS))
    }
    @Test fun modelValuesAreBoundedAndFallbackMatchesPattern() {
        val response = JSONObject().put("workflowSaverMotif", "UNSUPPORTED")
            .put("workflowSaverPace", 500).put("workflowSaverDensity", -20)
        val result = WorkflowSaverStyle.fromModel(response, BackgroundPattern.GLITTER_SPARKLES)
        assertEquals(WorkflowSaverMotif.SPARKLES, result.motif)
        assertEquals(1.0, result.pace, 0.0)
        assertEquals(3, result.density)
    }
    @Test fun saverSurvivesAtelierAndActiveProfileSerialization() {
        val style = WorkflowSaverStyle(WorkflowSaverMotif.RIBBONS, 0.8, 9)
        val pkg = AestheticCatalog.frutigerAero.copy(workflowSaver = style)
        val restored = AestheticPackage.fromJsonString(pkg.toJsonString())!!
        assertEquals(style, restored.workflowSaver)
        val profile = OrbitPresetProfiles.fromAestheticPackage(restored)
        val restoredProfile = OrbitThemeProfile.fromJsonString(profile.toJsonString())!!
        assertEquals(style, restoredProfile.toAestheticPackage().resolvedWorkflowSaver())
    }
}
