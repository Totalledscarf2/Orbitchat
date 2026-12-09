package com.example.core.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.customization.OrbitPresetProfiles
import com.example.customization.OrbitThemeProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.customizationDataStore by preferencesDataStore(name = "orbit_customization_store")

data class PersistedCustomizationState(
    val activeProfile: OrbitThemeProfile = OrbitPresetProfiles.cosmicGlass,
    val customProfiles: List<OrbitThemeProfile> = emptyList()
)

class CustomizationStore(context: Context) {
    private val dataStore = context.applicationContext.customizationDataStore

    private val KEY_ACTIVE_PROFILE = stringPreferencesKey("active_profile_json")
    private val KEY_CUSTOM_PROFILES = stringPreferencesKey("custom_profiles_json")

    val stateFlow: Flow<PersistedCustomizationState> = dataStore.data.map { prefs ->
        val activeRaw = prefs[KEY_ACTIVE_PROFILE]
        val active = activeRaw?.let { OrbitThemeProfile.fromJsonString(it, "active") }
            ?: OrbitPresetProfiles.cosmicGlass

        val listRaw = prefs[KEY_CUSTOM_PROFILES]
        val customList = if (listRaw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(listRaw)
                (0 until arr.length()).mapNotNull { i ->
                    OrbitThemeProfile.fromJsonString(arr.optString(i), "custom_$i")
                }
            }.getOrDefault(emptyList())
        }
        PersistedCustomizationState(activeProfile = active, customProfiles = customList)
    }

    suspend fun saveActiveProfile(profile: OrbitThemeProfile) {
        dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_PROFILE] = profile.toJsonString()
        }
    }

    suspend fun saveCustomProfiles(profiles: List<OrbitThemeProfile>) {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toJsonString()) }
        dataStore.edit { prefs ->
            prefs[KEY_CUSTOM_PROFILES] = arr.toString()
        }
    }
}
