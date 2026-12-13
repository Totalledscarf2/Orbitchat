package com.example.core.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.core.network.SecretsConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class ParsedGoogleServicesConfig(
    val projectId: String,
    val appId: String,
    val apiKey: String,
    val webClientId: String
)

object OrbitFirebaseBootstrap {
    private const val TAG = "OrbitFirebaseBootstrap"
    private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
    private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
    private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

    private val _firebaseReadyFlow = MutableStateFlow(false)
    val firebaseReadyFlow: StateFlow<Boolean> = _firebaseReadyFlow.asStateFlow()

    @Volatile
    private var appCheckInstalled = false

    fun isDefaultFirebaseAppReady(): Boolean =
        runCatching { FirebaseApp.getInstance() }.isSuccess

    fun isFirebaseInitialized(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }.getOrDefault(false)

    fun hasBundledGoogleServices(context: Context): Boolean =
        getResourceString(context, "google_app_id").isNotBlank()

    fun resolveGoogleWebClientId(context: Context): String {
        SecretsConfig.init(context.applicationContext)
        val userClientId = SecretsConfig.googleWebClientId
        if (userClientId.isNotBlank()) return userClientId
        return getResourceString(context, "default_web_client_id")
    }

    fun resolveFirestoreDatabaseId(context: Context): String {
        SecretsConfig.init(context.applicationContext)
        val customDb = SecretsConfig.firestoreDatabaseId
        if (customDb.isNotBlank()) return customDb
        val bundled = getResourceString(context, "firestore_database_id")
        if (bundled.isNotBlank()) return bundled
        return "(default)"
    }

    fun ensureInitialized(context: Context, intent: Intent? = null): Boolean {
        val appContext = context.applicationContext
        SecretsConfig.init(appContext)

        val alreadyInitialized = isFirebaseInitialized(appContext)
        if (!alreadyInitialized) {
            // 1. Try bundled google-services.json resources if present at compile time.
            if (hasBundledGoogleServices(appContext)) {
                runCatching { FirebaseApp.initializeApp(appContext) }
                    .onFailure { Log.w(TAG, "Standard FirebaseApp.initializeApp failed", it) }
            }
            // 2. Otherwise initialize dynamically from user-entered credentials in Llaves.
            if (!isFirebaseInitialized(appContext)) {
                val apiKey = SecretsConfig.firebaseApiKey
                val appId = SecretsConfig.firebaseAppId
                val projectId = SecretsConfig.firebaseProjectId
                if (apiKey.isNotBlank() && appId.isNotBlank() && projectId.isNotBlank()) {
                    val options = FirebaseOptions.Builder()
                        .setApiKey(apiKey)
                        .setApplicationId(appId)
                        .setProjectId(projectId)
                        .build()
                    runCatching { FirebaseApp.initializeApp(appContext, options) }
                        .onFailure { Log.e(TAG, "Dynamic FirebaseApp.initializeApp failed", it) }
                }
            }
        }

        val ready = isFirebaseInitialized(appContext)
        if (ready && !appCheckInstalled) {
            installAppCheckInternal(appContext, intent)
        }
        _firebaseReadyFlow.value = ready
        SecretsConfig.refreshRuntimeFlags(appContext)
        return ready
    }

    private fun installAppCheckInternal(context: Context, intent: Intent?) {
        runCatching {
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                if (!debugToken.isNullOrEmpty()) {
                    val persistenceKey = FirebaseApp.getInstance().persistenceKey
                    val prefs = context.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    prefs.edit().putString(DEBUG_SECRET_KEY, debugToken).commit()
                }
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            } else {
                val siteKey = getResourceString(context, "recaptcha_site_key")
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                }
            }
            appCheckInstalled = true
        }.onFailure { err ->
            Log.e(TAG, "Failed to install App Check provider", err)
        }
    }

    fun parseGoogleServicesJson(rawJson: String, targetPackageName: String): Result<ParsedGoogleServicesConfig> {
        return runCatching {
            val root = JSONObject(rawJson.trim())
            val projectInfo = root.optJSONObject("project_info")
                ?: throw IllegalArgumentException("Falta 'project_info' en el JSON.")
            val projectId = projectInfo.optString("project_id", "").trim()
            if (projectId.isBlank()) {
                throw IllegalArgumentException("Falta 'project_id' en el JSON.")
            }

            val clients = root.optJSONArray("client")
                ?: throw IllegalArgumentException("Falta la lista 'client' en el JSON.")
            if (clients.length() == 0) {
                throw IllegalArgumentException("No se encontraron clientes en el JSON.")
            }

            var selectedClient = clients.optJSONObject(0)
            for (i in 0 until clients.length()) {
                val candidate = clients.optJSONObject(i) ?: continue
                val pkg = candidate.optJSONObject("client_info")
                    ?.optJSONObject("android_client_info")
                    ?.optString("package_name", "")
                    .orEmpty()
                if (pkg == targetPackageName) {
                    selectedClient = candidate
                    break
                }
            }
            val client = selectedClient ?: throw IllegalArgumentException("Cliente inválido en el JSON.")
            val appId = client.optJSONObject("client_info")
                ?.optString("mobilesdk_app_id", "")
                .orEmpty()
                .trim()
            val apiKey = client.optJSONArray("api_key")
                ?.optJSONObject(0)
                ?.optString("current_key", "")
                .orEmpty()
                .trim()

            var webClientId = ""
            val oauthClients = client.optJSONArray("oauth_client")
            if (oauthClients != null) {
                for (i in 0 until oauthClients.length()) {
                    val oauth = oauthClients.optJSONObject(i) ?: continue
                    if (oauth.optInt("client_type", -1) == 3) {
                        val id = oauth.optString("client_id", "").trim()
                        if (id.isNotBlank()) {
                            webClientId = id
                            break
                        }
                    }
                }
            }

            if (appId.isBlank() || apiKey.isBlank()) {
                throw IllegalArgumentException("El JSON no contiene 'mobilesdk_app_id' o 'current_key'.")
            }

            ParsedGoogleServicesConfig(
                projectId = projectId,
                appId = appId,
                apiKey = apiKey,
                webClientId = webClientId
            )
        }
    }

    fun getResourceString(context: Context, name: String): String {
        val resId = context.resources.getIdentifier(name, "string", context.packageName)
        if (resId == 0) return ""
        return runCatching { context.getString(resId).trim() }.getOrDefault("")
    }
}
