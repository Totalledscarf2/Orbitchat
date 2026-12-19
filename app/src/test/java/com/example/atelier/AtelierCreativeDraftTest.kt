package com.example.atelier

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AtelierCreativeDraftTest {
    @Test fun newCreationsNeverReuseCatalogOrSavedIds() {
        val first = AtelierCreativeDraft()
        val second = AtelierCreativeDraft()
        assertFalse(first.packageDraft.isBuiltIn)
        assertNotEquals(first.packageDraft.id, second.packageDraft.id)
        assertNull(AestheticCatalog.findBuiltIn(first.packageDraft.id))
        val altered = first.edit(first.packageDraft.copy(id = "existing", name = "Original"))
        assertEquals(first.packageDraft.id, altered.packageDraft.id)
    }

    @Test fun editsUndoAndRedoPreserveIdentityAndClearRedoOnNewEdit() {
        val start = AtelierCreativeDraft()
        val edited = start.edit(start.packageDraft.copy(name = "Solstice"))
        val undone = edited.undoEdit()
        assertEquals(start.packageDraft, undone.packageDraft)
        assertEquals(edited.packageDraft, undone.redoEdit().packageDraft)
        assertTrue(undone.edit(undone.packageDraft.copy(name = "Otra")).redo.isEmpty())
        assertEquals(edited, edited.edit(edited.packageDraft))
    }

    @Test fun draftAndHistorySurviveSerialization() {
        val initial = AtelierCreativeDraft(brief = "Luz cálida", modelId = "provider/model", webResearch = true)
        val saver = WorkflowSaverStyle.fromModel(
            org.json.JSONObject().put("workflowSaverMotif", "FILM").put("workflowSaverPace", 0.4).put("workflowSaverDensity", 6),
            initial.packageDraft.backgroundPattern
        )
        val updated = initial.edit(initial.packageDraft.copy(name = "Órbita", layout = initial.packageDraft.layout.copy(pillarColumns = 2), workflowSaver = saver))
        val recovered = requireNotNull(AtelierCreativeDraft.decode(updated.encode()))
        assertEquals(updated, recovered)
        assertEquals(WorkflowSaverStyle(WorkflowSaverMotif.FILM, 0.4, 6), recovered.packageDraft.workflowSaver)
        assertEquals(initial.packageDraft.name, recovered.undoEdit().packageDraft.name)
        assertNull(AtelierCreativeDraft.decode("not json"))
    }

    @Test fun historyRemainsBounded() {
        var state = AtelierCreativeDraft()
        repeat(50) { state = state.edit(state.packageDraft.copy(name = "Estética $it")) }
        assertEquals(AtelierCreativeDraft.HISTORY_LIMIT, state.undo.size)
    }

    @Test fun accessibilityAuditFlagsLowContrast() {
        val pkg = newAtelierPackage()
        assertTrue(atelierContrastAudit(pkg).all { it.passes })
        val broken = pkg.copy(colors = pkg.colors.copy(textPrimaryHex = pkg.colors.backgroundHex))
        assertFalse(atelierContrastAudit(broken).first().passes)
    }
}
