package com.example.core.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.posters.PosterCollection
import com.example.posters.PosterProject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.postersDataStore by preferencesDataStore(name = "orbit_posters_store")

class PosterLocalStore(private val context: Context) {

    private val keyProjects = stringPreferencesKey("posters_projects_json")
    private val keyCollections = stringPreferencesKey("posters_collections_json")

    val projectsFlow: Flow<List<PosterProject>> = context.postersDataStore.data.map { prefs ->
        parseProjects(prefs[keyProjects]).sortedByDescending { it.updatedAtMillis }
    }

    val collectionsFlow: Flow<List<PosterCollection>> = context.postersDataStore.data.map { prefs ->
        parseCollections(prefs[keyCollections]).sortedByDescending { it.updatedAtMillis }
    }

    suspend fun getCurrentProjects(): List<PosterProject> =
        parseProjects(context.postersDataStore.data.first()[keyProjects])

    suspend fun getCurrentCollections(): List<PosterCollection> =
        parseCollections(context.postersDataStore.data.first()[keyCollections])

    suspend fun upsertProject(project: PosterProject) {
        context.postersDataStore.edit { prefs ->
            val current = parseProjects(prefs[keyProjects])
            val updated = (listOf(project) + current.filterNot { it.id == project.id }).take(60)
            prefs[keyProjects] = JSONArray(updated.map { it.toJsonObject() }).toString()
        }
    }

    suspend fun deleteProject(projectId: String) {
        context.postersDataStore.edit { prefs ->
            val current = parseProjects(prefs[keyProjects])
            val updated = current.filterNot { it.id == projectId }
            prefs[keyProjects] = JSONArray(updated.map { it.toJsonObject() }).toString()
        }
    }

    suspend fun replaceAllProjectsFromCloud(projects: List<PosterProject>) {
        context.postersDataStore.edit { prefs ->
            val sorted = projects.distinctBy { it.id }
                .sortedByDescending { it.updatedAtMillis }
                .take(60)
            prefs[keyProjects] = JSONArray(sorted.map { it.toJsonObject() }).toString()
        }
    }

    suspend fun upsertCollection(collection: PosterCollection) {
        context.postersDataStore.edit { prefs ->
            val current = parseCollections(prefs[keyCollections])
            val updated = (listOf(collection) + current.filterNot { it.id == collection.id }).take(30)
            prefs[keyCollections] = JSONArray(updated.map { it.toJsonObject() }).toString()
        }
    }

    suspend fun deleteCollection(collectionId: String) {
        context.postersDataStore.edit { prefs ->
            val current = parseCollections(prefs[keyCollections])
            val updated = current.filterNot { it.id == collectionId }
            prefs[keyCollections] = JSONArray(updated.map { it.toJsonObject() }).toString()

            val currentProjects = parseProjects(prefs[keyProjects])
            val cleanedProjects = currentProjects.map { p ->
                if (p.collectionId == collectionId) p.copy(collectionId = "") else p
            }
            prefs[keyProjects] = JSONArray(cleanedProjects.map { it.toJsonObject() }).toString()
        }
    }

    suspend fun replaceAllCollectionsFromCloud(collections: List<PosterCollection>) {
        context.postersDataStore.edit { prefs ->
            val sorted = collections.distinctBy { it.id }
                .sortedByDescending { it.updatedAtMillis }
                .take(30)
            prefs[keyCollections] = JSONArray(sorted.map { it.toJsonObject() }).toString()
        }
    }

    private fun parseProjects(raw: String?): List<PosterProject> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                PosterProject.fromJsonObject(arr.optJSONObject(i))
            }
        }.getOrDefault(emptyList())
    }

    private fun parseCollections(raw: String?): List<PosterCollection> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                PosterCollection.fromJsonObject(arr.optJSONObject(i))
            }
        }.getOrDefault(emptyList())
    }
}
