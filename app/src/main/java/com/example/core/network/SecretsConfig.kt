package com.example.core.network

import android.content.Context
import com.example.core.firebase.OrbitFirebaseBootstrap
import com.example.core.local.OrbitKeySlot
import com.example.core.local.OrbitKeyVault
import com.example.core.local.OrbitKeysSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OrbitIntegrationStatus(
    val firebaseAiReady: Boolean = false,
    val firebaseBundled: Boolean = false,
    val googleClientIdReady: Boolean = false,
    val geminiCustomKeyConfigured: Boolean = false,
    val openRouterConfigured: Boolean = false,
    val tavilyConfigured: Boolean = false,
    val spotifyConfigured: Boolean = false
)

object SecretsConfig {
    @Volatile
    private var vault: OrbitKeyVault? = null

    @Volatile
    private var appContext: Context? = null

    private val _statusFlow = MutableStateFlow(OrbitIntegrationStatus())
    val statusFlow: StateFlow<OrbitIntegrationStatus> = _statusFlow.asStateFlow()

    private val _snapshotFlow = MutableStateFlow(OrbitKeysSnapshot())
    val snapshotFlow: StateFlow<OrbitKeysSnapshot> = _snapshotFlow.asStateFlow()

    fun init(context: Context): OrbitKeyVault {
        val ctx = context.applicationContext
        appContext = ctx
        val existing = vault
        if (existing != null) return existing
        val created = OrbitKeyVault(ctx)
        vault = created
        syncFromVault(created)
        return created
    }

    val geminiApiKey: String
        get() = vault?.getGeminiApiKey().orEmpty()

    val openRouterApiKey: String
        get() = vault?.getOpenRouterApiKey().orEmpty()

    val githubToken: String
        get() = vault?.getGitHubToken().orEmpty()

    val tavilyApiKey: String
        get() = vault?.getTavilyApiKey().orEmpty()

    val spotifyClientId: String
        get() = vault?.getSpotifyClientId().orEmpty()

    val googleWebClientId: String
        get() = vault?.getGoogleWebClientId().orEmpty()

    val firebaseApiKey: String
        get() = vault?.getFirebaseApiKey().orEmpty()

    val firebaseAppId: String
        get() = vault?.getFirebaseAppId().orEmpty()

    val firebaseProjectId: String
        get() = vault?.getFirebaseProjectId().orEmpty()

    val firestoreDatabaseId: String
        get() = vault?.getFirestoreDatabaseId().orEmpty()

    val isGeminiConfigured: Boolean get() = geminiApiKey.isNotBlank()
    val isOpenRouterConfigured: Boolean get() = openRouterApiKey.isNotBlank()
    val isTavilyConfigured: Boolean get() = tavilyApiKey.isNotBlank()
    val isSpotifyConfigured: Boolean get() = spotifyClientId.isNotBlank()
    val isGoogleClientIdConfigured: Boolean get() = googleWebClientId.isNotBlank()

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

    fun refreshRuntimeFlags(context: Context) {
        appContext = context.applicationContext
        val v = vault ?: return
        syncFromVault(v)
    }

    fun status(): OrbitIntegrationStatus = _statusFlow.value

    private fun syncFromVault(v: OrbitKeyVault) {
        val snap = v.snapshot.value
        _snapshotFlow.value = snap
        val ctx = appContext
        val firebaseReady = if (ctx != null) {
            OrbitFirebaseBootstrap.isFirebaseInitialized(ctx)
        } else {
            OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()
        }
        val bundled = ctx != null && OrbitFirebaseBootstrap.hasBundledGoogleServices(ctx)
        val googleClientReady = snap.googleClientIdConfigured ||
            (ctx != null && OrbitFirebaseBootstrap.getResourceString(ctx, "default_web_client_id").isNotBlank())

        _statusFlow.value = OrbitIntegrationStatus(
            firebaseAiReady = firebaseReady,
            firebaseBundled = bundled,
            googleClientIdReady = googleClientReady,
            geminiCustomKeyConfigured = snap.geminiConfigured,
            openRouterConfigured = snap.openRouterConfigured,
            tavilyConfigured = snap.tavilyConfigured,
            spotifyConfigured = snap.spotifyConfigured
        )
    }
}
