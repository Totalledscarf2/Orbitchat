package com.example.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitPanel
import com.example.atelier.chipShape
import com.example.core.OrbitContainer
import com.example.core.firebase.OrbitFirebaseBootstrap
import com.example.core.local.OrbitKeySlot
import com.example.core.local.OrbitKeysSnapshot
import com.example.core.network.OrbitIntegrationStatus
import com.example.core.network.SecretsConfig
import com.example.core.network.isValidGitHubToken
import com.example.core.network.SpotifyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KeysUiState(
    val isTestingGemini: Boolean = false,
    val isTestingOpenRouter: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class KeysViewModel(
    private val container: OrbitContainer
) : ViewModel() {

    val snapshot: StateFlow<OrbitKeysSnapshot> = SecretsConfig.snapshotFlow
    val integrationStatus: StateFlow<OrbitIntegrationStatus> = SecretsConfig.statusFlow

    private val _uiState = MutableStateFlow(KeysUiState())
    val uiState: StateFlow<KeysUiState> = _uiState.asStateFlow()

    fun saveKey(slot: OrbitKeySlot, rawInput: String): Boolean {
        val clean = rawInput.trim()
        if (clean.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Ingresa un valor válido para ${slot.label}.", statusMessage = null)
            }
            return false
        }
        if (clean.any { it.isWhitespace() }) {
            _uiState.update {
                it.copy(errorMessage = "${slot.label} no debe contener espacios ni saltos de línea.", statusMessage = null)
            }
            return false
        }
        if (slot == OrbitKeySlot.GITHUB_TOKEN && !isValidGitHubToken(clean)) {
            _uiState.update { it.copy(errorMessage = "Ingresa un token personal de GitHub válido.", statusMessage = null) }
            return false
        }
        if (slot == OrbitKeySlot.GITHUB_TOKEN) {
            if (runCatching { SecretsConfig.saveKey(slot, clean) }.isFailure || !snapshot.value.githubConfigured) {
                _uiState.update { it.copy(errorMessage = "No se pudo guardar el token en la bóveda del dispositivo.", statusMessage = null) }
                return false
            }
        } else {
            SecretsConfig.saveKey(slot, clean)
            OrbitFirebaseBootstrap.ensureInitialized(container.appContext)
        }
        _uiState.update {
            it.copy(
                statusMessage = if (slot == OrbitKeySlot.GITHUB_TOKEN) "Token de GitHub guardado y cifrado en este dispositivo." else "${slot.label} guardada y cifrada en este dispositivo.",
                errorMessage = null
            )
        }
        return true
    }

    fun saveFirebaseRuntimeConfig(
        apiKey: String,
        appId: String,
        projectId: String,
        databaseId: String
    ): Boolean {
        val cleanApiKey = apiKey.trim()
        val cleanAppId = appId.trim()
        val cleanProjectId = projectId.trim()
        val cleanDbId = databaseId.trim()

        if (cleanApiKey.isBlank() && cleanAppId.isBlank() && cleanProjectId.isBlank() && cleanDbId.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Ingresa al menos un campo de Firebase para guardar.", statusMessage = null)
            }
            return false
        }
        val fields = listOf(cleanApiKey, cleanAppId, cleanProjectId, cleanDbId).filter { it.isNotBlank() }
        if (fields.any { value -> value.any { it.isWhitespace() } }) {
            _uiState.update {
                it.copy(errorMessage = "Los valores de Firebase no deben contener espacios ni saltos de línea.", statusMessage = null)
            }
            return false
        }

        if (cleanApiKey.isNotBlank()) SecretsConfig.saveKey(OrbitKeySlot.FIREBASE_API_KEY, cleanApiKey)
        if (cleanAppId.isNotBlank()) SecretsConfig.saveKey(OrbitKeySlot.FIREBASE_APP_ID, cleanAppId)
        if (cleanProjectId.isNotBlank()) SecretsConfig.saveKey(OrbitKeySlot.FIREBASE_PROJECT_ID, cleanProjectId)
        if (cleanDbId.isNotBlank()) SecretsConfig.saveKey(OrbitKeySlot.FIRESTORE_DATABASE_ID, cleanDbId)

        val initialized = OrbitFirebaseBootstrap.ensureInitialized(container.appContext)
        _uiState.update {
            it.copy(
                statusMessage = if (initialized) {
                    "Configuración Firebase guardada e inicializada en la app."
                } else {
                    "Campos guardados. Completa API Key, App ID y Project ID para activar Firebase."
                },
                errorMessage = null
            )
        }
        return true
    }

    fun importGoogleServicesJson(rawJson: String): Boolean {
        val parsedResult = OrbitFirebaseBootstrap.parseGoogleServicesJson(
            rawJson = rawJson,
            targetPackageName = container.appContext.packageName
        )
        return parsedResult.fold(
            onSuccess = { cfg ->
                SecretsConfig.saveKey(OrbitKeySlot.FIREBASE_API_KEY, cfg.apiKey)
                SecretsConfig.saveKey(OrbitKeySlot.FIREBASE_APP_ID, cfg.appId)
                SecretsConfig.saveKey(OrbitKeySlot.FIREBASE_PROJECT_ID, cfg.projectId)
                if (cfg.webClientId.isNotBlank()) {
                    SecretsConfig.saveKey(OrbitKeySlot.GOOGLE_WEB_CLIENT_ID, cfg.webClientId)
                }
                val initialized = OrbitFirebaseBootstrap.ensureInitialized(container.appContext)
                _uiState.update {
                    it.copy(
                        statusMessage = if (initialized) {
                            "Credenciales importadas (${cfg.projectId}) y Firebase activado localmente."
                        } else {
                            "Credenciales importadas y cifradas en Llaves."
                        },
                        errorMessage = null
                    )
                }
                true
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        errorMessage = err.localizedMessage ?: "El contenido JSON de google-services no es válido.",
                        statusMessage = null
                    )
                }
                false
            }
        )
    }

    fun clearKey(slot: OrbitKeySlot) {
        SecretsConfig.clearKey(slot)
        OrbitFirebaseBootstrap.ensureInitialized(container.appContext)
        _uiState.update {
            it.copy(statusMessage = "${slot.label} eliminada de la bóveda local.", errorMessage = null)
        }
    }

    fun clearFirebaseConfig() {
        SecretsConfig.clearKey(OrbitKeySlot.FIREBASE_API_KEY)
        SecretsConfig.clearKey(OrbitKeySlot.FIREBASE_APP_ID)
        SecretsConfig.clearKey(OrbitKeySlot.FIREBASE_PROJECT_ID)
        SecretsConfig.clearKey(OrbitKeySlot.FIRESTORE_DATABASE_ID)
        OrbitFirebaseBootstrap.ensureInitialized(container.appContext)
        _uiState.update {
            it.copy(statusMessage = "Credenciales personalizadas de Firebase eliminadas.", errorMessage = null)
        }
    }

    fun clearAllKeys() {
        SecretsConfig.clearAllKeys()
        OrbitFirebaseBootstrap.ensureInitialized(container.appContext)
        _uiState.update {
            it.copy(statusMessage = "Todas las llaves fueron borradas del dispositivo.", errorMessage = null)
        }
    }

    fun testGeminiKey(candidateInput: String) {
        val targetKey = candidateInput.trim().ifBlank { SecretsConfig.geminiApiKey }
        if (targetKey.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Ingresa o guarda primero tu Gemini API Key para probarla.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingGemini = true, errorMessage = null, statusMessage = null) }
            container.geminiAi.verifyUserGeminiKey(targetKey)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isTestingGemini = false, statusMessage = msg) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isTestingGemini = false,
                            errorMessage = err.localizedMessage ?: "No se pudo validar la clave con Google AI Studio."
                        )
                    }
                }
        }
    }

    fun testOpenRouterKey(candidateInput: String) {
        val targetKey = candidateInput.trim().ifBlank { SecretsConfig.openRouterApiKey }
        if (targetKey.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Ingresa o guarda primero tu OpenRouter API Key para probarla.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingOpenRouter = true, errorMessage = null, statusMessage = null) }
            container.openRouterClient.verifyApiKey(targetKey)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isTestingOpenRouter = false, statusMessage = msg) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isTestingOpenRouter = false,
                            errorMessage = err.localizedMessage ?: "No se pudo validar la clave con OpenRouter."
                        )
                    }
                }
        }
    }

    fun clearNotices() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun provideFactory(container: OrbitContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { KeysViewModel(container) }
            }
    }
}

@Composable
fun OrbitKeysScreen(
    keysViewModel: KeysViewModel,
    spotifyConnected: Boolean,
    onOpenMusic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val context = LocalContext.current

    val snapshot by keysViewModel.snapshot.collectAsStateWithLifecycle()
    val status by keysViewModel.integrationStatus.collectAsStateWithLifecycle()
    val uiState by keysViewModel.uiState.collectAsStateWithLifecycle()

    var geminiDraft by rememberSaveable { mutableStateOf("") }
    var openRouterDraft by rememberSaveable { mutableStateOf("") }
    var githubDraft by remember { mutableStateOf("") }
    var tavilyDraft by rememberSaveable { mutableStateOf("") }
    var spotifyDraft by rememberSaveable { mutableStateOf("") }
    var googleClientIdDraft by rememberSaveable { mutableStateOf("") }
    var firebaseApiKeyDraft by rememberSaveable { mutableStateOf("") }
    var firebaseAppIdDraft by rememberSaveable { mutableStateOf("") }
    var firebaseProjectIdDraft by rememberSaveable { mutableStateOf("") }
    var firestoreDbIdDraft by rememberSaveable { mutableStateOf("") }

    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var googleServicesJsonDraft by remember { mutableStateOf("") }

    val configuredCount = listOf(
        snapshot.geminiConfigured,
        snapshot.openRouterConfigured,
        snapshot.tavilyConfigured,
        snapshot.githubConfigured,
        snapshot.spotifyConfigured,
        snapshot.googleClientIdConfigured,
        snapshot.firebaseApiKeyConfigured && snapshot.firebaseAppIdConfigured && snapshot.firebaseProjectIdConfigured
    ).count { it }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OrbitDepartmentHeader(
                title = "Llaves",
                subtitle = "Bóveda local para API Keys, Client IDs y Firebase",
                accent = c.primary,
                badge = "$configuredCount/6 ACTIVAS · AES-256 LOCAL"
            )
        }

        item {
            OrbitPanel(accentColor = c.primary, contentPadding = PaddingValues(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp))
                    Text("Sin secretos obligatorios al compilar", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "ORBIT compila y arranca sin requerir google-services.json ni claves embebidas. " +
                        "Todas las API keys y Client IDs que guardes aquí se cifran en tu dispositivo con Android Keystore (AES-256-GCM).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = c.tertiary, modifier = Modifier.size(16.dp))
                    Text(
                        if (status.firebaseAiReady) {
                            "Firebase activo (${if (status.firebaseBundled) "compilado" else "Llaves"}). Si añades tu Gemini API Key, se priorizará automáticamente."
                        } else {
                            "Modo directo sin Firebase: pega tu Gemini API Key abajo para usar todas las funciones de IA inmediatamente."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tertiary
                    )
                }
            }
        }

        uiState.statusMessage?.let { msg ->
            item {
                OrbitPanel(accentColor = c.primary, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = c.primary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { keysViewModel.clearNotices() }) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = c.primary)
                        }
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            item {
                OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = { keysViewModel.clearNotices() }) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar error", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item {
            KeyEntryCard(
                title = "Gemini API Key (Google AI Studio)",
                description = "Pega tu API key de aistudio.google.com para Intelligence, Atelier, Posters, Wallpapers y Singulus. Funciona incluso sin Firebase ni google-services.json.",
                placeholder = "AIza...",
                configured = snapshot.geminiConfigured,
                maskedValue = snapshot.geminiMasked,
                draftValue = geminiDraft,
                onDraftChange = { geminiDraft = it },
                onSave = {
                    if (keysViewModel.saveKey(OrbitKeySlot.GEMINI, geminiDraft)) {
                        geminiDraft = ""
                    }
                },
                onClear = {
                    keysViewModel.clearKey(OrbitKeySlot.GEMINI)
                    geminiDraft = ""
                },
                accent = c.tertiary,
                inputTestTag = "keys_gemini_input",
                saveTestTag = "keys_gemini_save",
                inactiveStatusText = if (status.firebaseAiReady) "Opcional · Firebase activo" else "Requerida sin Firebase",
                extraAction = {
                    OutlinedButton(
                        onClick = { keysViewModel.testGeminiKey(geminiDraft) },
                        enabled = !uiState.isTestingGemini && (geminiDraft.isNotBlank() || snapshot.geminiConfigured),
                        shape = aes.chipShape()
                    ) {
                        if (uiState.isTestingGemini) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = c.tertiary)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Probar")
                    }
                }
            )
        }

        item {
            KeyEntryCard(
                title = "OpenRouter API Key",
                description = "Habilita el catálogo multi-modelo y chat con modelos externos en Intelligence.",
                placeholder = "sk-or-v1-...",
                configured = snapshot.openRouterConfigured,
                maskedValue = snapshot.openRouterMasked,
                draftValue = openRouterDraft,
                onDraftChange = { openRouterDraft = it },
                onSave = {
                    if (keysViewModel.saveKey(OrbitKeySlot.OPENROUTER, openRouterDraft)) {
                        openRouterDraft = ""
                    }
                },
                onClear = {
                    keysViewModel.clearKey(OrbitKeySlot.OPENROUTER)
                    openRouterDraft = ""
                },
                accent = c.primary,
                inputTestTag = "keys_openrouter_input",
                saveTestTag = "keys_openrouter_save",
                extraAction = {
                    OutlinedButton(
                        onClick = { keysViewModel.testOpenRouterKey(openRouterDraft) },
                        enabled = !uiState.isTestingOpenRouter && (openRouterDraft.isNotBlank() || snapshot.openRouterConfigured),
                        shape = aes.chipShape()
                    ) {
                        if (uiState.isTestingOpenRouter) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = c.primary)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Probar")
                    }
                }
            )
        }

        item {
            KeyEntryCard(
                title = "Token de GitHub",
                description = "Importa o sube archivos HTML desde Code Studio. Limita el token al repositorio elegido: Contents: Read-only para importar o Read and write para subir.",
                placeholder = "github_pat_…",
                configured = snapshot.githubConfigured,
                maskedValue = "••••",
                draftValue = githubDraft,
                onDraftChange = { githubDraft = it.take(512) },
                onSave = { if (keysViewModel.saveKey(OrbitKeySlot.GITHUB_TOKEN, githubDraft)) githubDraft = "" },
                onClear = { keysViewModel.clearKey(OrbitKeySlot.GITHUB_TOKEN); githubDraft = "" },
                accent = c.primary,
                inputTestTag = "keys_github_input",
                saveTestTag = "keys_github_save"
            )
        }

        item {
            KeyEntryCard(
                title = "Tavily Search API Key",
                description = "Activa los comandos @busca, @exhaustivo e @investigación en Intelligence y el dossier web en Atelier.",
                placeholder = "tvly-...",
                configured = snapshot.tavilyConfigured,
                maskedValue = snapshot.tavilyMasked,
                draftValue = tavilyDraft,
                onDraftChange = { tavilyDraft = it },
                onSave = {
                    if (keysViewModel.saveKey(OrbitKeySlot.TAVILY, tavilyDraft)) {
                        tavilyDraft = ""
                    }
                },
                onClear = {
                    keysViewModel.clearKey(OrbitKeySlot.TAVILY)
                    tavilyDraft = ""
                },
                accent = c.secondary,
                inputTestTag = "keys_tavily_input",
                saveTestTag = "keys_tavily_save"
            )
        }

        item {
            KeyEntryCard(
                title = "Spotify Client ID",
                description = if (spotifyConnected) {
                    "Tu cuenta de Spotify está vinculada con OAuth 2.0 PKCE. No se requiere Client Secret en Android."
                } else {
                    "Ingresa el Client ID de tu app en Spotify Developer Dashboard (OAuth 2.0 PKCE no requiere Client Secret)."
                },
                placeholder = "Client ID de 32 caracteres...",
                configured = snapshot.spotifyConfigured,
                maskedValue = snapshot.spotifyMasked,
                draftValue = spotifyDraft,
                onDraftChange = { spotifyDraft = it },
                onSave = {
                    if (keysViewModel.saveKey(OrbitKeySlot.SPOTIFY_CLIENT_ID, spotifyDraft)) {
                        spotifyDraft = ""
                    }
                },
                onClear = {
                    keysViewModel.clearKey(OrbitKeySlot.SPOTIFY_CLIENT_ID)
                    spotifyDraft = ""
                },
                accent = aes.departmentAccents.music,
                inputTestTag = "keys_spotify_input",
                saveTestTag = "keys_spotify_save",
                maskInput = false,
                headerFooter = {
                    Surface(
                        shape = aes.chipShape(),
                        color = c.surfaceElevated.copy(alpha = 0.65f),
                        border = BorderStroke(0.8.dp, c.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Redirect URI para Spotify Dashboard", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                Text(SpotifyRepository.REDIRECT_URI, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Spotify Redirect URI", SpotifyRepository.REDIRECT_URI))
                                    Toast.makeText(context, "Redirect URI copiada", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copiar Redirect URI", tint = aes.departmentAccents.music)
                            }
                        }
                    }
                },
                extraAction = {
                    OutlinedButton(
                        onClick = onOpenMusic,
                        enabled = snapshot.spotifyConfigured,
                        shape = aes.chipShape()
                    ) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ir a Music")
                    }
                }
            )
        }

        item {
            KeyEntryCard(
                title = "Google Sign-In Client ID (OAuth Web)",
                description = "OAuth 2.0 Web Client ID para iniciar sesión con Google (ORBIT ID) cuando la app se compila sin google-services.json.",
                placeholder = "1234567890-xxxx.apps.googleusercontent.com",
                configured = snapshot.googleClientIdConfigured,
                maskedValue = snapshot.googleClientIdMasked,
                draftValue = googleClientIdDraft,
                onDraftChange = { googleClientIdDraft = it },
                onSave = {
                    if (keysViewModel.saveKey(OrbitKeySlot.GOOGLE_WEB_CLIENT_ID, googleClientIdDraft)) {
                        googleClientIdDraft = ""
                    }
                },
                onClear = {
                    keysViewModel.clearKey(OrbitKeySlot.GOOGLE_WEB_CLIENT_ID)
                    googleClientIdDraft = ""
                },
                accent = c.primary,
                inputTestTag = "keys_google_client_id_input",
                saveTestTag = "keys_google_client_id_save",
                inactiveStatusText = if (status.googleClientIdReady) "Activo (compilado)" else "Sin configurar",
                maskInput = false,
                iconOverride = Icons.Default.AccountCircle
            )
        }

        item {
            FirebaseRuntimeConfigCard(
                snapshot = snapshot,
                firebaseReady = status.firebaseAiReady,
                firebaseBundled = status.firebaseBundled,
                apiKeyDraft = firebaseApiKeyDraft,
                onApiKeyChange = { firebaseApiKeyDraft = it },
                appIdDraft = firebaseAppIdDraft,
                onAppIdChange = { firebaseAppIdDraft = it },
                projectIdDraft = firebaseProjectIdDraft,
                onProjectIdChange = { firebaseProjectIdDraft = it },
                databaseIdDraft = firestoreDbIdDraft,
                onDatabaseIdChange = { firestoreDbIdDraft = it },
                onSaveAll = {
                    if (keysViewModel.saveFirebaseRuntimeConfig(
                            apiKey = firebaseApiKeyDraft,
                            appId = firebaseAppIdDraft,
                            projectId = firebaseProjectIdDraft,
                            databaseId = firestoreDbIdDraft
                        )
                    ) {
                        firebaseApiKeyDraft = ""
                        firebaseAppIdDraft = ""
                        firebaseProjectIdDraft = ""
                        firestoreDbIdDraft = ""
                    }
                },
                onOpenImportJson = { showImportJsonDialog = true },
                onClearFirebase = {
                    keysViewModel.clearFirebaseConfig()
                    firebaseApiKeyDraft = ""
                    firebaseAppIdDraft = ""
                    firebaseProjectIdDraft = ""
                    firestoreDbIdDraft = ""
                },
                accent = c.tertiary
            )
        }

        if (configuredCount > 0) {
            item {
                OrbitActionButton(
                    text = "Eliminar todas las llaves guardadas",
                    icon = Icons.Default.DeleteOutline,
                    accent = MaterialTheme.colorScheme.error,
                    onClick = { showClearAllConfirm = true },
                    modifier = Modifier.fillMaxWidth().testTag("keys_clear_all_button")
                )
            }
        }
    }

    if (showImportJsonDialog) {
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Importar google-services.json", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Pega el contenido de tu google-services.json. Se extraerán automáticamente Firebase API Key, App ID, Project ID y Google Client ID en tu bóveda cifrada local.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    OutlinedTextField(
                        value = googleServicesJsonDraft,
                        onValueChange = { googleServicesJsonDraft = it },
                        label = { Text("Contenido JSON") },
                        placeholder = { Text("{ \"project_info\": { ... } }") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth().testTag("keys_import_json_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (keysViewModel.importGoogleServicesJson(googleServicesJsonDraft)) {
                            googleServicesJsonDraft = ""
                            showImportJsonDialog = false
                        }
                    },
                    enabled = googleServicesJsonDraft.isNotBlank()
                ) {
                    Text("Importar y activar", color = c.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Eliminar todas las llaves?", color = c.textPrimary) },
            text = {
                Text(
                    "Se borrarán todas las API keys, Client IDs y credenciales de Firebase guardadas en la bóveda local de este dispositivo.",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        keysViewModel.clearAllKeys()
                        geminiDraft = ""
                        openRouterDraft = ""
                        tavilyDraft = ""
                        spotifyDraft = ""
                        googleClientIdDraft = ""
                        firebaseApiKeyDraft = ""
                        firebaseAppIdDraft = ""
                        firebaseProjectIdDraft = ""
                        firestoreDbIdDraft = ""
                        showClearAllConfirm = false
                    }
                ) {
                    Text("Eliminar todo", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun FirebaseRuntimeConfigCard(
    snapshot: OrbitKeysSnapshot,
    firebaseReady: Boolean,
    firebaseBundled: Boolean,
    apiKeyDraft: String,
    onApiKeyChange: (String) -> Unit,
    appIdDraft: String,
    onAppIdChange: (String) -> Unit,
    projectIdDraft: String,
    onProjectIdChange: (String) -> Unit,
    databaseIdDraft: String,
    onDatabaseIdChange: (String) -> Unit,
    onSaveAll: () -> Unit,
    onOpenImportJson: () -> Unit,
    onClearFirebase: () -> Unit,
    accent: Color
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var revealApiKey by remember { mutableStateOf(false) }

    val customConfigured = snapshot.firebaseApiKeyConfigured &&
        snapshot.firebaseAppIdConfigured &&
        snapshot.firebaseProjectIdConfigured
    val anyCustomSaved = snapshot.firebaseApiKeyConfigured ||
        snapshot.firebaseAppIdConfigured ||
        snapshot.firebaseProjectIdConfigured ||
        snapshot.firestoreDatabaseIdConfigured

    OrbitPanel(accentColor = if (firebaseReady) accent else c.border) {
        OrbitKeyCardHeader(
            title = "Firebase Runtime (reemplaza google-services.json)",
            status = when {
                customConfigured -> "Activo (Llaves)"
                firebaseBundled && firebaseReady -> "Activo (compilado)"
                firebaseReady -> "Activo"
                else -> "Opcional · Modo local"
            },
            icon = if (firebaseReady) Icons.Default.CheckCircle else Icons.Default.Cloud,
            titleColor = c.textPrimary,
            statusColor = if (firebaseReady) accent else c.textSecondary,
            testTagPrefix = "keys_firebase"
        )

        Spacer(Modifier.height(6.dp))
        Text(
            "Si compilaste la app sin google-services.json y quieres activar Cloud Firestore u ORBIT ID, ingresa estos datos aquí o impórtalos con 1 toque desde tu JSON.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary
        )

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = apiKeyDraft,
            onValueChange = onApiKeyChange,
            singleLine = true,
            label = {
                Text(
                    if (snapshot.firebaseApiKeyConfigured) {
                        "Firebase API Key (${snapshot.firebaseApiKeyMasked})"
                    } else {
                        "Firebase API Key (current_key)"
                    }
                )
            },
            placeholder = { Text("AIzaSy...") },
            visualTransformation = if (revealApiKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { revealApiKey = !revealApiKey }) {
                    Icon(
                        imageVector = if (revealApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (revealApiKey) "Ocultar Firebase API Key" else "Mostrar Firebase API Key",
                        tint = c.textSecondary
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("keys_firebase_api_key_input")
        )

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = appIdDraft,
            onValueChange = onAppIdChange,
            singleLine = true,
            label = {
                Text(
                    if (snapshot.firebaseAppIdConfigured) {
                        "Firebase App ID (${snapshot.firebaseAppIdMasked})"
                    } else {
                        "Firebase App ID (mobilesdk_app_id)"
                    }
                )
            },
            placeholder = { Text("1:1234567890:android:abcdef123456") },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().testTag("keys_firebase_app_id_input")
        )

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = projectIdDraft,
            onValueChange = onProjectIdChange,
            singleLine = true,
            label = {
                Text(
                    if (snapshot.firebaseProjectIdConfigured) {
                        "Firebase Project ID (${snapshot.firebaseProjectIdMasked})"
                    } else {
                        "Firebase Project ID (project_id)"
                    }
                )
            },
            placeholder = { Text("mi-proyecto-firebase") },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().testTag("keys_firebase_project_id_input")
        )

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = databaseIdDraft,
            onValueChange = onDatabaseIdChange,
            singleLine = true,
            label = {
                Text(
                    if (snapshot.firestoreDatabaseIdConfigured) {
                        "Firestore Database ID (${snapshot.firestoreDatabaseIdMasked})"
                    } else {
                        "Firestore Database ID (opcional, por defecto incluido)"
                    }
                )
            },
            placeholder = { Text("(default)") },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().testTag("keys_firestore_db_id_input")
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrbitActionButton(
                text = "Guardar Firebase",
                icon = Icons.Default.Save,
                enabled = apiKeyDraft.isNotBlank() || appIdDraft.isNotBlank() || projectIdDraft.isNotBlank() || databaseIdDraft.isNotBlank(),
                onClick = onSaveAll,
                accent = accent,
                modifier = Modifier.weight(1f).testTag("keys_firebase_save")
            )
            OutlinedButton(
                onClick = onOpenImportJson,
                shape = aes.chipShape(),
                modifier = Modifier.testTag("keys_import_json_button")
            ) {
                Icon(Icons.Default.DataObject, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pegar JSON")
            }
            if (anyCustomSaved) {
                IconButton(onClick = onClearFirebase) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar configuración Firebase",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
internal fun OrbitKeyCardHeader(
    title: String,
    status: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    titleColor: Color,
    statusColor: Color,
    testTagPrefix: String
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.padding(top = 2.dp).size(20.dp)
            )
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                modifier = Modifier.weight(1f).testTag("$testTagPrefix-title")
            )
        }
        Text(
            status,
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            modifier = Modifier.padding(start = 28.dp).testTag("$testTagPrefix-status")
        )
    }
}

@Composable
private fun KeyEntryCard(
    title: String,
    description: String,
    placeholder: String,
    configured: Boolean,
    maskedValue: String,
    draftValue: String,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    accent: Color,
    inputTestTag: String,
    saveTestTag: String,
    inactiveStatusText: String = "Sin configurar",
    maskInput: Boolean = true,
    iconOverride: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.VpnKey,
    headerFooter: (@Composable () -> Unit)? = null,
    extraAction: (@Composable () -> Unit)? = null
) {
    val c = LocalOrbitAesthetic.current.colors
    var revealText by remember { mutableStateOf(!maskInput) }

    OrbitPanel(accentColor = if (configured) accent else c.border) {
        OrbitKeyCardHeader(
            title = title,
            status = if (configured) "Activa · $maskedValue" else inactiveStatusText,
            icon = if (configured) Icons.Default.CheckCircle else iconOverride,
            titleColor = c.textPrimary,
            statusColor = if (configured) accent else c.textSecondary,
            testTagPrefix = inputTestTag
        )

        Spacer(Modifier.height(6.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)

        if (headerFooter != null) {
            Spacer(Modifier.height(8.dp))
            headerFooter()
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = draftValue,
            onValueChange = onDraftChange,
            singleLine = true,
            label = { Text(if (configured) "Reemplazar valor ($maskedValue)" else "Ingresar valor") },
            placeholder = { Text(placeholder) },
            visualTransformation = if (revealText) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = if (maskInput) KeyboardType.Password else KeyboardType.Ascii
            ),
            trailingIcon = {
                IconButton(onClick = { revealText = !revealText }) {
                    Icon(
                        imageVector = if (revealText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (revealText) "Ocultar valor" else "Mostrar valor",
                        tint = c.textSecondary
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().testTag(inputTestTag)
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrbitActionButton(
                text = "Guardar",
                icon = Icons.Default.Save,
                enabled = draftValue.isNotBlank(),
                onClick = onSave,
                accent = accent,
                modifier = Modifier.weight(1f).testTag(saveTestTag)
            )
            if (extraAction != null) {
                extraAction()
            }
            if (configured) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar $title",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
