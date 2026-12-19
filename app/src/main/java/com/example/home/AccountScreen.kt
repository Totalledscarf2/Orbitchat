package com.example.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitPanel
import com.example.core.firebase.onGoogleSignInClicked
import com.example.core.network.SecretsConfig
import com.example.core.network.SpotifyRepository

@Composable
fun OrbitAccountScreen(
    homeViewModel: HomeViewModel,
    credentialManager: CredentialManager,
    spotifyConnected: Boolean,
    onOpenKeys: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profile by homeViewModel.profile.collectAsStateWithLifecycle()
    val status by homeViewModel.integrationStatus.collectAsStateWithLifecycle()
    val isSignedIn = homeViewModel.isSignedIn

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OrbitDepartmentHeader(
                title = "Cuenta · ORBIT ID",
                subtitle = if (isSignedIn) {
                    "Tu identidad en la nube y estado de integraciones"
                } else {
                    "Modo sin cuenta activo · Inicia sesión para sincronizar tus datos"
                },
                accent = c.primary,
                badge = if (isSignedIn) profile?.orbitHandle ?: "CONECTADO" else "SIN CUENTA (INVITADO)"
            )
        }

        item {
            OrbitPolishSettings()
        }

        if (!isSignedIn) {
            item {
                OrbitPanel(accentColor = c.primary) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = c.primary, modifier = Modifier.size(36.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Inicia sesión con tu ORBIT ID", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                            Text(
                                "Por defecto exploras ORBIT sin cuenta. Inicia sesión con Google para sincronizar conversaciones, Memoria Inteligente y apps de Code Studio, saldo de tokens Tavily, estéticas en Atelier, tu Estilo personalizado, identidades Singulus y Colecciones.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                    }

                    if (authError != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(authError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }

                    if (isSigningIn) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = c.primary)
                            Text("Autenticando con Google...", style = MaterialTheme.typography.bodyMedium, color = c.primary)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OrbitActionButton(
                        text = "Iniciar sesión con Google",
                        icon = Icons.AutoMirrored.Filled.Login,
                        enabled = !isSigningIn,
                        onClick = {
                            isSigningIn = true
                            authError = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = { isSigningIn = false },
                                onAuthCancelled = { isSigningIn = false },
                                onAuthError = { msg ->
                                    isSigningIn = false
                                    authError = msg
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("account_google_sign_in_button")
                    )
                }
            }
        } else {
            item {
                OrbitPanel(accentColor = c.primary) {
                    Text("PERFIL ORBIT ID", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(profile?.displayName ?: "Explorador ORBIT", style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                    Text(profile?.orbitHandle ?: "@orbit", style = MaterialTheme.typography.bodyMedium, color = c.secondary)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Tokens Tavily disponibles: ${profile?.searchTokensRemaining ?: 60} · Búsquedas realizadas: ${profile?.totalSearchesUsed ?: 0}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary
                    )
                    Text("Estética activa en la nube: ${aes.name}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    OrbitActionButton(
                        text = "Cerrar sesión de ORBIT ID",
                        icon = Icons.AutoMirrored.Filled.Logout,
                        accent = MaterialTheme.colorScheme.error,
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().testTag("account_sign_out_button")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ESTADO DE INTEGRACIONES", style = MaterialTheme.typography.labelMedium, color = c.primary)
            }
            Spacer(Modifier.height(6.dp))
            OrbitActionButton(
                text = "Administrar Llaves (API Keys y Spotify)",
                icon = Icons.Default.VpnKey,
                accent = c.secondary,
                onClick = onOpenKeys,
                modifier = Modifier.fillMaxWidth().testTag("account_open_keys_button")
            )
        }

        item {
            AccountIntegrationCard(
                title = "ORBIT ID & Cloud Firestore",
                ready = isSignedIn || (status.firebaseAiReady && status.googleClientIdReady),
                detail = when {
                    isSignedIn -> "Sincronización activa bajo tu UID (Chats, Memoria Inteligente, Code Studio, Atelier, Estilo y Singulus)."
                    !status.firebaseAiReady || !status.googleClientIdReady -> "Pendiente: añade tu Google Sign-In Client ID y credenciales Firebase en el apartado Llaves para activar ORBIT ID."
                    else -> "Lista · Inicia sesión arriba con Google para sincronizar tus datos y estilos en la nube."
                }
            )
        }
        item {
            AccountIntegrationCard(
                title = "Firebase AI Logic / Gemini",
                ready = status.firebaseAiReady || status.geminiCustomKeyConfigured,
                detail = when {
                    status.geminiCustomKeyConfigured -> "Activa · Usando tu Gemini API Key personal cifrada en Llaves."
                    status.firebaseAiReady -> "Completamente implementada · Motor Firebase AI integrado activo (también puedes añadir tu API key en Llaves)."
                    else -> "Pendiente: ingresa tu Gemini API Key gratuita (o credenciales de Firebase) en el apartado Llaves."
                }
            )
        }
        item {
            AccountIntegrationCard(
                title = "OpenRouter API (Intelligence)",
                ready = status.openRouterConfigured,
                detail = if (status.openRouterConfigured) {
                    "Activa · Tu llave local cifrada está lista para el catálogo y chat."
                } else {
                    "Pendiente: ingresa tu OpenRouter API Key en el apartado Llaves."
                }
            )
        }
        item {
            AccountIntegrationCard(
                title = "Tavily Search API (@busca / @exhaustivo / @investigación)",
                ready = status.tavilyConfigured,
                detail = if (status.tavilyConfigured) {
                    "Activa · Búsqueda web configurada en tu bóveda local."
                } else {
                    "Pendiente: ingresa tu Tavily API Key en el apartado Llaves."
                }
            )
        }
        item {
            AccountIntegrationCard(
                title = "Spotify Web API (Music)",
                ready = status.spotifyConfigured && spotifyConnected,
                detail = when {
                    !status.spotifyConfigured -> "Pendiente: ingresa tu Spotify Client ID en el apartado Llaves y registra ${SpotifyRepository.REDIRECT_URI} en Spotify Developer Dashboard."
                    spotifyConnected -> "Completamente implementada · Cuenta de Spotify conectada."
                    else -> "Llave lista · Conecta tu cuenta desde la sección Music."
                }
            )
        }
    }
}

@Composable
private fun AccountIntegrationCard(
    title: String,
    ready: Boolean,
    detail: String
) {
    val c = LocalOrbitAesthetic.current.colors
    OrbitPanel(accentColor = if (ready) c.primary else c.secondary, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                if (ready) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ready) c.primary else c.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        }
        Spacer(Modifier.height(4.dp))
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
    }
}

@Composable
private fun OrbitPolishSettings() {
    val context = LocalContext.current
    val c = LocalOrbitAesthetic.current.colors
    var showChanges by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(com.example.core.ui.OrbitCompletionNotifications.isEnabled(context)) }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        enabled = granted
        com.example.core.ui.OrbitCompletionNotifications.setEnabled(context, granted)
    }
    OrbitPanel(accentColor = c.primary) {
        Text("Experiencia ORBIT", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Avisar cuando termine una respuesta en segundo plano", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            androidx.compose.material3.Switch(checked = enabled, onCheckedChange = { checked ->
                if (checked && android.os.Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    enabled = checked
                    com.example.core.ui.OrbitCompletionNotifications.setEnabled(context, checked)
                }
            })
        }
        androidx.compose.material3.TextButton(onClick = { showChanges = true }) { Text("Registro de cambios") }
    }
    if (showChanges) androidx.compose.material3.AlertDialog(
        onDismissRequest = { showChanges = false },
        title = { Text("Orbit Polish") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Chat · borradores, duplicación, deshacer eliminación y modelo de respuesta.")
                Text("OpenRouter · precios y capacidades visibles.")
                Text("Code Studio · ruta, lenguaje, cambios pendientes, tiempo y reintento.")
                Text("Estilo · restablecimiento de colores, transiciones y navegación recordada.")
                Text("Android · respuesta lista en segundo plano y feedback háptico.")
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { showChanges = false }) { Text("Cerrar") } }
    )
}
