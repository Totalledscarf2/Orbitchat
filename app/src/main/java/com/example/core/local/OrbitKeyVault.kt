package com.example.core.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class OrbitKeySlot(val storageKey: String, val label: String) {
    GEMINI("enc_gemini_api_key", "Gemini API Key"),
    OPENROUTER("enc_openrouter_api_key", "OpenRouter API Key"),
    TAVILY("enc_tavily_api_key", "Tavily API Key"),
    GITHUB_TOKEN("enc_github_token", "Token de GitHub"),
    SPOTIFY_CLIENT_ID("enc_spotify_client_id", "Spotify Client ID"),
    GOOGLE_WEB_CLIENT_ID("enc_google_web_client_id", "Google Sign-In Client ID"),
    FIREBASE_API_KEY("enc_firebase_api_key", "Firebase API Key"),
    FIREBASE_APP_ID("enc_firebase_app_id", "Firebase App ID"),
    FIREBASE_PROJECT_ID("enc_firebase_project_id", "Firebase Project ID"),
    FIRESTORE_DATABASE_ID("enc_firestore_database_id", "Firestore Database ID")
}

data class OrbitKeysSnapshot(
    val geminiConfigured: Boolean = false,
    val geminiMasked: String = "",
    val openRouterConfigured: Boolean = false,
    val openRouterMasked: String = "",
    val tavilyConfigured: Boolean = false,
    val tavilyMasked: String = "",
    val spotifyConfigured: Boolean = false,
    val spotifyMasked: String = "",
    val googleClientIdConfigured: Boolean = false,
    val googleClientIdMasked: String = "",
    val firebaseApiKeyConfigured: Boolean = false,
    val firebaseApiKeyMasked: String = "",
    val firebaseAppIdConfigured: Boolean = false,
    val firebaseAppIdMasked: String = "",
    val firebaseProjectIdConfigured: Boolean = false,
    val firebaseProjectIdMasked: String = "",
    val firestoreDatabaseIdConfigured: Boolean = false,
    val firestoreDatabaseIdMasked: String = "",
    val githubConfigured: Boolean = false
)

class OrbitKeyVault(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val githubPrefs = appContext.getSharedPreferences("orbit_github_token_vault", Context.MODE_PRIVATE)

    private fun storage(slot: OrbitKeySlot) = if (slot == OrbitKeySlot.GITHUB_TOKEN) githubPrefs else prefs

    @Volatile
    private var geminiCache: String = ""

    @Volatile
    private var openRouterCache: String = ""

    @Volatile
    private var tavilyCache: String = ""

    @Volatile
    private var spotifyCache: String = ""

    @Volatile
    private var googleClientIdCache: String = ""

    @Volatile
    private var firebaseApiKeyCache: String = ""

    @Volatile
    private var firebaseAppIdCache: String = ""

    @Volatile
    private var firebaseProjectIdCache: String = ""

    @Volatile
    private var firestoreDatabaseIdCache: String = ""

    @Volatile
    private var githubTokenCache: String = ""

    private val _snapshot = MutableStateFlow(OrbitKeysSnapshot())
    val snapshot: StateFlow<OrbitKeysSnapshot> = _snapshot.asStateFlow()

    init {
        geminiCache = readDecrypted(OrbitKeySlot.GEMINI)
        openRouterCache = readDecrypted(OrbitKeySlot.OPENROUTER)
        tavilyCache = readDecrypted(OrbitKeySlot.TAVILY)
        spotifyCache = readDecrypted(OrbitKeySlot.SPOTIFY_CLIENT_ID)
        googleClientIdCache = readDecrypted(OrbitKeySlot.GOOGLE_WEB_CLIENT_ID)
        firebaseApiKeyCache = readDecrypted(OrbitKeySlot.FIREBASE_API_KEY)
        firebaseAppIdCache = readDecrypted(OrbitKeySlot.FIREBASE_APP_ID)
        firebaseProjectIdCache = readDecrypted(OrbitKeySlot.FIREBASE_PROJECT_ID)
        firestoreDatabaseIdCache = readDecrypted(OrbitKeySlot.FIRESTORE_DATABASE_ID)
        githubTokenCache = readDecrypted(OrbitKeySlot.GITHUB_TOKEN)
        publishSnapshot()
    }

    fun getGitHubToken(): String = githubTokenCache
    fun getGeminiApiKey(): String = geminiCache
    fun getOpenRouterApiKey(): String = openRouterCache
    fun getTavilyApiKey(): String = tavilyCache
    fun getSpotifyClientId(): String = spotifyCache
    fun getGoogleWebClientId(): String = googleClientIdCache
    fun getFirebaseApiKey(): String = firebaseApiKeyCache
    fun getFirebaseAppId(): String = firebaseAppIdCache
    fun getFirebaseProjectId(): String = firebaseProjectIdCache
    fun getFirestoreDatabaseId(): String = firestoreDatabaseIdCache

    fun saveKey(slot: OrbitKeySlot, rawValue: String) {
        val clean = sanitizeInput(rawValue)
        if (clean.isBlank()) {
            clearKey(slot)
            return
        }
        val encrypted = encryptValue(clean)
        storage(slot).edit().putString(slot.storageKey, encrypted).apply()
        setCache(slot, clean)
        publishSnapshot()
    }

    fun clearKey(slot: OrbitKeySlot) {
        storage(slot).edit().remove(slot.storageKey).apply()
        setCache(slot, "")
        publishSnapshot()
    }

    fun clearAll() {
        val editor = prefs.edit()
        OrbitKeySlot.entries.forEach { slot ->
            if (slot == OrbitKeySlot.GITHUB_TOKEN) githubPrefs.edit().remove(slot.storageKey).apply()
            else editor.remove(slot.storageKey)
            setCache(slot, "")
        }
        editor.apply()
        publishSnapshot()
    }

    private fun setCache(slot: OrbitKeySlot, value: String) {
        when (slot) {
            OrbitKeySlot.GEMINI -> geminiCache = value
            OrbitKeySlot.OPENROUTER -> openRouterCache = value
            OrbitKeySlot.TAVILY -> tavilyCache = value
            OrbitKeySlot.GITHUB_TOKEN -> githubTokenCache = value
            OrbitKeySlot.SPOTIFY_CLIENT_ID -> spotifyCache = value
            OrbitKeySlot.GOOGLE_WEB_CLIENT_ID -> googleClientIdCache = value
            OrbitKeySlot.FIREBASE_API_KEY -> firebaseApiKeyCache = value
            OrbitKeySlot.FIREBASE_APP_ID -> firebaseAppIdCache = value
            OrbitKeySlot.FIREBASE_PROJECT_ID -> firebaseProjectIdCache = value
            OrbitKeySlot.FIRESTORE_DATABASE_ID -> firestoreDatabaseIdCache = value
        }
    }

    private fun publishSnapshot() {
        _snapshot.value = OrbitKeysSnapshot(
            geminiConfigured = geminiCache.isNotBlank(),
            geminiMasked = maskSecret(geminiCache),
            openRouterConfigured = openRouterCache.isNotBlank(),
            openRouterMasked = maskSecret(openRouterCache),
            tavilyConfigured = tavilyCache.isNotBlank(),
            tavilyMasked = maskSecret(tavilyCache),
            spotifyConfigured = spotifyCache.isNotBlank(),
            spotifyMasked = maskSecret(spotifyCache),
            googleClientIdConfigured = googleClientIdCache.isNotBlank(),
            googleClientIdMasked = maskSecret(googleClientIdCache),
            firebaseApiKeyConfigured = firebaseApiKeyCache.isNotBlank(),
            firebaseApiKeyMasked = maskSecret(firebaseApiKeyCache),
            firebaseAppIdConfigured = firebaseAppIdCache.isNotBlank(),
            firebaseAppIdMasked = maskSecret(firebaseAppIdCache),
            firebaseProjectIdConfigured = firebaseProjectIdCache.isNotBlank(),
            firebaseProjectIdMasked = firebaseProjectIdCache,
            firestoreDatabaseIdConfigured = firestoreDatabaseIdCache.isNotBlank(),
            firestoreDatabaseIdMasked = firestoreDatabaseIdCache,
            githubConfigured = githubTokenCache.isNotBlank()
        )
    }

    private fun readDecrypted(slot: OrbitKeySlot): String {
        val payload = storage(slot).getString(slot.storageKey, null)?.takeIf { it.isNotBlank() } ?: return ""
        return runCatching { decryptValue(payload) }.getOrDefault("")
    }

    private fun encryptValue(plainText: String): String {
        val key = getOrCreateAesKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decryptValue(payload: String): String {
        val parts = payload.split(":", limit = 2)
        if (parts.size != 2) return ""
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val key = getOrCreateAesKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    private fun getOrCreateAesKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun sanitizeInput(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("YOUR_", ignoreCase = true)) return ""
        return trimmed
    }

    private fun maskSecret(value: String): String {
        if (value.isBlank()) return ""
        return if (value.length >= 10) {
            "${value.take(4)}••••${value.takeLast(4)}"
        } else if (value.length >= 5) {
            "••••${value.takeLast(4)}"
        } else {
            "••••"
        }
    }

    companion object {
        private const val PREFS_NAME = "orbit_encrypted_keys_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "orbit_user_api_keys_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
