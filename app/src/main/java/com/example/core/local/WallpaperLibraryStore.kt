package com.example.core.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.atelier.AestheticCatalog
import com.example.wallpapers.AtelierStyleRegistry
import com.example.wallpapers.SavedWallpaperItem
import com.example.wallpapers.WallpaperDesignSchema
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.wallpaperDataStore by preferencesDataStore(name = "orbit_wallpapers_store")

class WallpaperLibraryStore(private val context: Context) {

    private val keyDraftDesign = stringPreferencesKey("active_wallpaper_draft_json")
    private val keyDraftHistory = stringPreferencesKey("active_wallpaper_history_json")
    private val keySavedLibrary = stringPreferencesKey("saved_wallpapers_library_json")

    val draftDesignFlow: Flow<WallpaperDesignSchema> = context.wallpaperDataStore.data.map { prefs ->
        val raw = prefs[keyDraftDesign]
        raw?.let { WallpaperDesignSchema.fromJsonString(it) }
            ?: AtelierStyleRegistry.buildStarterDesign(AestheticCatalog.frutigerMetro)
    }

    val draftHistoryFlow: Flow<List<WallpaperDesignSchema>> = context.wallpaperDataStore.data.map { prefs ->
        val raw = prefs[keyDraftHistory] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { WallpaperDesignSchema.fromJsonObject(it) }
            }
        }.getOrDefault(emptyList())
    }

    val savedLibraryFlow: Flow<List<SavedWallpaperItem>> = context.wallpaperDataStore.data.map { prefs ->
        val raw = prefs[keySavedLibrary] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { SavedWallpaperItem.fromJsonObject(it) }
            }.sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    suspend fun saveDraft(design: WallpaperDesignSchema, history: List<WallpaperDesignSchema>) {
        context.wallpaperDataStore.edit { prefs ->
            prefs[keyDraftDesign] = design.toJsonString()
            prefs[keyDraftHistory] = JSONArray(history.take(10).map { it.toJsonObject() }).toString()
        }
    }

    suspend fun upsertSavedItem(item: SavedWallpaperItem) {
        context.wallpaperDataStore.edit { prefs ->
            val current = prefs[keySavedLibrary]?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.let { SavedWallpaperItem.fromJsonObject(it) }
                    }
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(item) + current.filterNot { it.id == item.id }).take(40)
            prefs[keySavedLibrary] = JSONArray(updated.map { it.toJsonObject() }).toString()
        }
    }

    suspend fun deleteSavedItem(id: String) {
        context.wallpaperDataStore.edit { prefs ->
            val current = prefs[keySavedLibrary]?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.let { SavedWallpaperItem.fromJsonObject(it) }
                    }
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it.id == id }
            prefs[keySavedLibrary] = JSONArray(updated.map { it.toJsonObject() }).toString()
        }
    }
}
