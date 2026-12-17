package com.example.intelligence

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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitPanel
import com.example.core.network.AiModelDescriptor

@Composable
fun ModelCatalogDialog(
    models: List<AiModelDescriptor>,
    selectedModel: AiModelDescriptor,
    isRefreshing: Boolean,
    statusMessage: String?,
    onRefresh: () -> Unit,
    onSelect: (AiModelDescriptor) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    var filterText by remember { mutableStateOf("") }
    val filtered = remember(models, filterText) {
        val q = filterText.trim().lowercase()
        if (q.isBlank()) models else models.filter {
            it.name.lowercase().contains(q) || it.id.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Catálogo de Modelos (${filtered.size})", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualizar OpenRouter", tint = c.primary)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Buscar por nombre, visión, OpenRouter...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (!statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = c.secondary)
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { model ->
                        val isSelected = model.id == selectedModel.id
                        OrbitPanel(
                            accentColor = if (isSelected) c.primary else null,
                            onClick = { onSelect(model) },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Text(model.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = buildString {
                                    append(if (model.provider == "openrouter") "OpenRouter" else "Gemini Integrado")
                                    append(" · ${model.contextLength / 1000}k ctx")
                                    if (model.supportsVision) append(" · Visión")
                                    if (model.supportsTools) append(" · Herramientas")
                                    if (model.promptPricePerMillion > 0.0) {
                                        append(" · $${"%.2f".format(model.promptPricePerMillion)}/1M")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.primary
                            )
                            if (model.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(model.description, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = c.primary) }
        }
    )
}

@Composable
fun GenerationParamsDialog(
    temperature: Double,
    maxTokens: Int,
    autonomousSearch: Boolean,
    onApply: (Double, Int, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onTitleSettings: () -> Unit = {}
) {
    val c = LocalOrbitAesthetic.current.colors
    var temp by remember { mutableFloatStateOf(temperature.toFloat()) }
    var maxTok by remember { mutableFloatStateOf(maxTokens.toFloat()) }
    var autoSearch by remember { mutableStateOf(autonomousSearch) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = { Text("Parámetros de Generación", style = MaterialTheme.typography.titleLarge, color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Temperatura: ${"%.2f".format(temp)}", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Slider(value = temp, onValueChange = { temp = it }, valueRange = 0f..1.5f)
                }
                Column {
                    Text("Máximo de tokens de salida: ${maxTok.toInt()}", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Slider(value = maxTok, onValueChange = { maxTok = it }, valueRange = 512f..8192f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Búsqueda autónoma Tavily", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text("Permite al modelo OpenRouter decidir cuándo buscar en Tavily (1 token).", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    Switch(checked = autoSearch, onCheckedChange = { autoSearch = it })
                }
                TextButton(onClick = onTitleSettings) { Text("Configurar títulos inteligentes") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(temp.toDouble(), maxTok.toInt(), autoSearch) }) {
                Text("Aplicar", color = c.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = c.textSecondary) }
        }
    )
}

@Composable
fun ConversationTitleSettingsDialog(
    enabled: Boolean,
    modelId: String,
    loadModels: suspend () -> List<AiModelDescriptor>,
    onApply: (Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    var active by remember { mutableStateOf(enabled) }
    var model by remember { mutableStateOf(modelId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Títulos inteligentes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Generar automáticamente", modifier = Modifier.weight(1f))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Text("Elige un modelo distinto al del chat. Gemini nativo es el predeterminado; OpenRouter usa tu API Key y puede generar un coste adicional.", style = MaterialTheme.typography.bodySmall)
                com.example.core.ui.OrbitModelPicker(
                    selectedId = model, onSelect = { model = it }, loadModels = loadModels,
                    textOnly = true, enabled = active
                )
                Text("Solo se envían fragmentos del primer intercambio al modelo elegido. Si falla, se conserva el título inicial. No se modifican títulos personalizados ni chats temporales.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onApply(active, model) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
