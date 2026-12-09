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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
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
import com.example.core.local.OrbitKeySlot
import com.example.core.local.OrbitKeysSnapshot
import com.example.core.network.SecretsConfig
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
        SecretsConfig.saveKey(slot, clean)
        _uiState.update {
            it.copy(
                statusMessage = "${slot.label} guardada y cifrada en este dispositivo.",
                errorMessage = null
            )
        }
        return true
    }

    fun clearKey(slot: OrbitKeySlot) {
        SecretsConfig.clearKey(slot)
        _uiState.update {
            it.copy(statusMessage = "${slot.label} eliminada de la bóveda local.", errorMessage = null)
        }
    }

    fun clearAllKeys() {
        SecretsConfig.clearAllKeys()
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
    val uiState by keysViewModel.uiState.collectAsStateWithLifecycle()

    var geminiDraft by rememberSaveable { mutableStateOf("") }
    var openRouterDraft by rememberSaveable { mutableStateOf("") }
    var tavilyDraft by rememberSaveable { mutableStateOf("") }
    var spotifyDraft by rememberSaveable { mutableStateOf("") }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val configuredCount = listOf(
        snapshot.geminiConfigured,
        snapshot.openRouterConfigured,
        snapshot.tavilyConfigured,
        snapshot.spotifyConfigured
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
                subtitle = "Bóveda local para tus API Keys y clave de Spotify",
                accent = c.primary,
                badge = "$configuredCount/4 ACTIVAS · AES-256 LOCAL"
            )
        }

        item {
            OrbitPanel(accentColor = c.primary, contentPadding = PaddingValues(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp))
                    Text("Sin secretos en el frontend", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ninguna API key ni credencial externa se compila en la app ni se sube a servidores propios. " +
                        "Las llaves que ingreses aquí se cifran localmente con Android Keystore (AES-256-GCM) y solo salen hacia su proveedor al usar cada función.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = c.tertiary, modifier = Modifier.size(16.dp))
                    Text(
                        "Si dejas Gemini vacío, ORBIT usa el motor integrado sin clave mediante App Check; si pegas tu clave gratuita de Google AI Studio, se usará automáticamente.",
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
                description = "Opcional: pega tu API key gratuita de aistudio.google.com para usar tu propia cuota en Intelligence, Atelier y Singulus. Si se deja vacía, funciona el respaldo integrado.",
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
                inactiveStatusText = "Opcional · Integrado activo",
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
                title = "Clave de Spotify (Client ID)",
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

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Eliminar todas las llaves?", color = c.textPrimary) },
            text = {
                Text(
                    "Se borrarán Gemini API Key, OpenRouter API Key, Tavily API Key y Spotify Client ID de la bóveda local de este dispositivo.",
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
    headerFooter: (@Composable () -> Unit)? = null,
    extraAction: (@Composable () -> Unit)? = null
) {
    val c = LocalOrbitAesthetic.current.colors
    var revealText by remember { mutableStateOf(false) }

    OrbitPanel(accentColor = if (configured) accent else c.border) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (configured) Icons.Default.CheckCircle else Icons.Default.VpnKey,
                    contentDescription = null,
                    tint = if (configured) accent else c.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            }
            Text(
                text = if (configured) "Activa · $maskedValue" else inactiveStatusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (configured) accent else c.textSecondary
            )
        }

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
            label = { Text(if (configured) "Reemplazar clave ($maskedValue)" else "Ingresar clave") },
            placeholder = { Text(placeholder) },
            visualTransformation = if (revealText) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password
            ),
            trailingIcon = {
                IconButton(onClick = { revealText = !revealText }) {
                    Icon(
                        imageVector = if (revealText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (revealText) "Ocultar clave" else "Mostrar clave",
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
