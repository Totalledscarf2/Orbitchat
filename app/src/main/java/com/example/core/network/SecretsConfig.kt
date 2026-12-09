package com.example.core.network

import android.content.Context
import com.example.core.local.OrbitKeySlot
import com.example.core.local.OrbitKeyVault
import com.example.core.local.OrbitKeysSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OrbitIntegrationStatus(
    val firebaseAiReady: Boolean = true,
    val geminiCustomKeyConfigured: Boolean = false,
    val openRouterConfigured: Boolean,
    val tavilyConfigured: Boolean,
    val spotifyConfigured: Boolean
)

object SecretsConfig {
    @Volatile
    private var vault: OrbitKeyVault? = null

    private val _statusFlow = MutableStateFlow(
        OrbitIntegrationStatus(
            firebaseAiReady = true,
            geminiCustomKeyConfigured = false,
            openRouterConfigured = false,
            tavilyConfigured = false,
            spotifyConfigured = false
        )
    )
    val statusFlow: StateFlow<OrbitIntegrationStatus> = _statusFlow.asStateFlow()

    private val _snapshotFlow = MutableStateFlow(OrbitKeysSnapshot())
    val snapshotFlow: StateFlow<OrbitKeysSnapshot> = _snapshotFlow.asStateFlow()

    fun init(context: Context): OrbitKeyVault {
        val existing = vault
        if (existing != null) return existing
        val created = OrbitKeyVault(context.applicationContext)
        vault = created
        syncFromVault(created)
        return created
    }

    val geminiApiKey: String
        get() = vault?.getGeminiApiKey().orEmpty()

    val openRouterApiKey: String
        get() = vault?.getOpenRouterApiKey().orEmpty()

    val tavilyApiKey: String
        get() = vault?.getTavilyApiKey().orEmpty()

    val spotifyClientId: String
        get() = vault?.getSpotifyClientId().orEmpty()

    val isGeminiConfigured: Boolean get() = geminiApiKey.isNotBlank()
    val isOpenRouterConfigured: Boolean get() = openRouterApiKey.isNotBlank()
    val isTavilyConfigured: Boolean get() = tavilyApiKey.isNotBlank()
    val isSpotifyConfigured: Boolean get() = spotifyClientId.isNotBlank()

    fun saveKey(slot: OrbitKeySlot, rawValue: String) {
        val v = vault ?: return
        v.saveKey(slot, rawValue)
        syncFromVault(v)
    }

    fun clearKey(slot: OrbitKeySlot) {
        val v = vault ?: return
        v.clearKey(slot)
        syncFromVault(v)
    }

    fun clearAllKeys() {
        val v = vault ?: return
        v.clearAll()
        syncFromVault(v)
    }

    fun status(): OrbitIntegrationStatus = _statusFlow.value

    private fun syncFromVault(v: OrbitKeyVault) {
        val snap = v.snapshot.value
        _snapshotFlow.value = snap
        _statusFlow.value = OrbitIntegrationStatus(
            firebaseAiReady = true,
            geminiCustomKeyConfigured = snap.geminiConfigured,
            openRouterConfigured = snap.openRouterConfigured,
            tavilyConfigured = snap.tavilyConfigured,
            spotifyConfigured = snap.spotifyConfigured
        )
    }
}

