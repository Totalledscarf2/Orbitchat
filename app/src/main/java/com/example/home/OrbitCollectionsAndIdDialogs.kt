package com.example.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitPanel
import com.example.core.firebase.OrbitCollectionItem
import com.example.core.firebase.OrbitUserProfile
import com.example.core.network.OrbitIntegrationStatus
import com.example.core.network.SpotifyRepository

@Composable
fun OrbitIdAndStatusDialog(
    profile: OrbitUserProfile?,
    status: OrbitIntegrationStatus,
    spotifyConnected: Boolean,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("ORBIT ID y Estado de Integraciones", style = MaterialTheme.typography.titleLarge)
                Text(
                    profile?.let { "${it.displayName} (${it.orbitHandle})" } ?: "Cargando perfil...",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.primary
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OrbitPanel(contentPadding = PaddingValues(12.dp)) {
                        Text("SALDO DE TOKENS TAVILY", style = MaterialTheme.typography.labelMedium, color = c.primary)
                        Text("${profile?.searchTokensRemaining ?: 60} tokens disponibles · ${profile?.totalSearchesUsed ?: 0} búsquedas realizadas", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        Text("Estética activa: ${aes.name}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    }
                }
                item {
                    IntegrationStatusRow(
                        name = "ORBIT ID & Cloud Firestore",
                        ready = true,
                        detail = "Completamente implementada · Persistencia cifrada por UID y reglas Zero-Trust."
                    )
                }
                item {
                    IntegrationStatusRow(
                        name = "Firebase AI Logic / Gemini",
                        ready = status.firebaseAiReady || status.geminiCustomKeyConfigured,
                        detail = when {
                            status.geminiCustomKeyConfigured -> "Activa · Usando tu Gemini API Key personal cifrada en Llaves."
                            status.firebaseAiReady -> "Completamente implementada · Motor integrado activo (puedes añadir tu API key gratuita en Llaves)."
                            else -> "Pendiente: ingresa tu Gemini API Key en el apartado Llaves."
                        }
                    )
                }
                item {
                    IntegrationStatusRow(
                        name = "OpenRouter API (Intelligence)",
                        ready = status.openRouterConfigured,
                        detail = if (status.openRouterConfigured) {
                            "Completamente implementada · Catálogo dinámico y chat multimodelo activos."
                        } else {
                            "Pendiente: ingresa tu OpenRouter API Key en el apartado Llaves."
                        }
                    )
                }
                item {
                    IntegrationStatusRow(
                        name = "Tavily Search API (@busca / @exhaustivo / @investigación)",
                        ready = status.tavilyConfigured,
                        detail = if (status.tavilyConfigured) {
                            "Completamente implementada · Búsqueda e investigación web listas."
                        } else {
                            "Pendiente: ingresa tu Tavily API Key en el apartado Llaves."
                        }
                    )
                }
                item {
                    IntegrationStatusRow(
                        name = "Spotify Web API (Music)",
                        ready = status.spotifyConfigured && spotifyConnected,
                        detail = when {
                            !status.spotifyConfigured -> "Pendiente: ingresa tu Spotify Client ID en Llaves y registra ${SpotifyRepository.REDIRECT_URI} en Spotify Developer Dashboard."
                            spotifyConnected -> "Completamente implementada · Cuenta Spotify vinculada mediante OAuth PKCE."
                            else -> "Credencial lista · Pulsa 'Conectar con Spotify' en Music para autorizar tu cuenta."
                        }
                    )
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    OrbitActionButton(
                        text = "Cerrar sesión de ORBIT ID",
                        icon = Icons.Default.Logout,
                        accent = MaterialTheme.colorScheme.error,
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun IntegrationStatusRow(
    name: String,
    ready: Boolean,
    detail: String
) {
    val c = LocalOrbitAesthetic.current.colors
    OrbitPanel(
        accentColor = if (ready) c.primary else c.secondary,
        contentPadding = PaddingValues(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (ready) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ready) c.primary else c.secondary
            )
            Text(name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        }
        Spacer(Modifier.height(4.dp))
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
    }
}

@Composable
fun OrbitCollectionsDialog(
    items: List<OrbitCollectionItem>,
    onOpenPillar: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Colecciones ORBIT (${items.size})", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (items.isEmpty()) {
                Text(
                    "Guarda conversaciones de Intelligence, estéticas de Atelier, canciones de Music o identidades de Singulus en tu colección compartida.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        OrbitPanel(
                            onClick = {
                                onDismiss()
                                onOpenPillar(item.pillar)
                            },
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.pillar.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.primary)
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                    if (item.subtitle.isNotBlank()) {
                                        Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 2)
                                    }
                                }
                                IconButton(onClick = { onRemove(item.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar elemento", tint = c.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}
