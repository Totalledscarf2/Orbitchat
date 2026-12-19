package com.example.core.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class CodeStudioStorageTest {
    private fun project(): OrbitCodeApp {
        val revisions = (1..25).map { i ->
            OrbitCodeAppVersion(i, "prompt $i", "revision $i", "<html>revisión $i 🎵</html>", i.toLong())
        }
        return OrbitCodeApp("app_" + UUID.randomUUID(), "Test", "Descripción", revisions.last().htmlCode,
            "model", "Model", "Orbit", 1L, 25L, revisions)
    }

    @Test fun legacyParserPreservesAllVersionsAndUnicode() {
        val app = project()
        assertEquals(listOf(app), CodeAppsLocalStore.parseLegacy(JSONArray(listOf(app.toJson())).toString()))
        assertEquals(64, codeStudioHash(app.htmlCode).length)
        assertNotEquals(codeStudioHash(app.htmlCode), codeStudioHash(app.htmlCode + " "))
    }

    @Test fun malformedLegacyIsNotSilentlyDiscarded() {
        val app = project().toJson()
        app.getJSONArray("versions").put(JSONObject().put("versionNumber", 26))
        assertTrue(runCatching { CodeAppsLocalStore.parseLegacy(JSONArray(listOf(app)).toString()) }.isFailure)
    }

    @Test fun localStorageKeepsHistoryAndIsolatesAccounts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val old = project()
        val raw = JSONArray(listOf(old.toJson())).toString()
        context.codeAppsDataStore.edit { it[stringPreferencesKey("orbit_code_apps_json")] = raw }
        val store = CodeAppsLocalStore(context)
        assertEquals(old, store.records(null).single { it.app.id == old.id }.app)
        assertEquals(raw, java.io.File(context.filesDir, "code_studio_v1/legacy_backup.json").readText())
        assertEquals(old, store.records(null).single { it.app.id == old.id }.app)
        val original = project()
        val app = original.copy(
            files = mapOf("css/main.css" to "body {color: blue}", "app.js" to ""),
            versions = original.versions.map { it.copy(files = mapOf("app.js" to "console.log(${it.versionNumber})")) },
            agentHistory = listOf(CodeAgentTurn("user", "Project-only context", 1), CodeAgentTurn("assistant", "Plan", 2)),
            agentInstructions = "Keep the palette",
            pendingProposal = "{\"proposal\":\"persisted\"}"
        )
        val owner = UUID.randomUUID().toString()
        val other = UUID.randomUUID().toString()
        store.upsertApp(app, owner)
        val local = store.records(owner).single { it.app.id == app.id }
        assertEquals(app, local.app)
        assertTrue(local.pending)
        assertFalse(store.records(other).any { it.app.id == app.id })
        assertFalse(store.records(null).any { it.app.id == app.id })
        store.cacheRemote(owner, app.copy(title = "Remote"), "v2:remote")
        assertEquals(app, store.records(owner).single { it.app.id == app.id }.app)
        store.acknowledge(owner, local, "v2:base")
        assertFalse(store.records(owner).single { it.app.id == app.id }.pending)
        store.deleteApp(app.id, owner)
        val deleted = store.records(owner).single { it.app.id == app.id }
        assertTrue(deleted.deleted && deleted.pending)
        store.acknowledge(owner, deleted, null)
        store.cacheRemote(owner, app, "legacy:old")
        assertTrue(store.records(owner).single { it.app.id == app.id }.deleted)
    }
}
