package com.example.core.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.network.AiModelDescriptor

@Composable
fun OrbitModelPicker(
    selectedId: String,
    onSelect: (String) -> Unit,
    loadModels: suspend () -> List<AiModelDescriptor>,
    textOnly: Boolean = false,
    enabled: Boolean = true,
    dialogOnly: Boolean = false,
    allowNativeGemini: Boolean = true,
    onDismiss: () -> Unit = {}
) {
    val prefs = LocalContext.current.applicationContext.getSharedPreferences("orbit_model_picker", Context.MODE_PRIVATE)
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet().orEmpty()) }
    var recent by remember { mutableStateOf(prefs.getString("recent", "").orEmpty().split("\n").filter { it.isNotBlank() }) }
    var open by remember { mutableStateOf(dialogOnly) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Todos") }
    var capability by remember { mutableStateOf("Cualquiera") }
    var models by remember { mutableStateOf(emptyList<AiModelDescriptor>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(open, retry) {
        if (open) {
            loading = true
            error = null
            try { models = loadModels().distinctBy { it.id } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { error = e.localizedMessage ?: "No se pudo cargar el catálogo." }
            finally { loading = false }
        }
    }
    if (!dialogOnly) OutlinedButton(onClick = { query = ""; open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text((models.firstOrNull { it.id == selectedId }?.name ?: selectedId.ifBlank { "Gemini nativo" }) + " ▾")
    }
    if (open) Dialog(onDismissRequest = { open = false; onDismiss() }) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Seleccionar modelo", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(query, { query = it }, label = { Text("Buscar modelo o proveedor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (allowNativeGemini) TextButton(onClick = { onSelect(""); open = false }) { Text("Gemini nativo") }
                Row { listOf("Todos", "Favoritos", "Recientes").forEach { tab ->
                    TextButton(onClick = { filter = tab }) { Text(if (filter == tab) "• $tab" else tab) }
                } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("Cualquiera", "Visión", "Herramientas").forEach { option ->
                        TextButton(onClick = { capability = option }) { Text(if (capability == option) "• $option" else option, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error); TextButton(onClick = { retry++ }) { Text("Reintentar") } }
                val matches = remember(models, query, filter, capability, favorites, recent, textOnly) { models.filter { m ->
                    val output = m.modalityLabel.substringAfter("->", "")
                    (if (textOnly) output.contains("text", true) else output.contains("text", true) || output.contains("image", true)) &&
                    query.trim().split(Regex("\\s+")).all { m.name.contains(it, true) || m.id.contains(it, true) } &&
                    (filter != "Favoritos" || m.id in favorites) && (filter != "Recientes" || m.id in recent) &&
                    (capability != "Visión" || m.supportsVision) && (capability != "Herramientas" || m.supportsTools)
                }.sortedWith(compareBy<AiModelDescriptor> { if (filter == "Recientes") recent.indexOf(it.id) else if (it.id in favorites) 0 else 1 }.thenBy { it.name.lowercase() }) }
                if (!loading && matches.isEmpty() && error == null) Text("No hay modelos coincidentes.")
                LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                    items(matches.size, key = { matches[it].id }) { index ->
                        val m = matches[index]
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f).clickable {
                                recent = (listOf(m.id) + recent.filterNot { it == m.id }).take(20)
                                prefs.edit().putString("recent", recent.joinToString("\n")).apply()
                                onSelect(m.id); open = false
                            }.padding(vertical = 8.dp)) {
                                Text(m.name)
                                Text(m.id, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    buildList {
                                        add(if (m.modalityLabel.substringAfter("->", "").contains("image", true)) "Genera imágenes" else "Texto")
                                        if (m.supportsVision) add("Visión")
                                        if (m.supportsTools) add("Herramientas")
                                        if (m.supportsFiles) add("Archivos")
                                    }.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (m.provider == "openrouter") Text(
                                    "USD / 1M · Entrada " + priceLabel(m.promptPricePerMillion) + " · Salida " + priceLabel(m.completionPricePerMillion),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            TextButton(onClick = {
                                favorites = if (m.id in favorites) favorites - m.id else favorites + m.id
                                prefs.edit().putStringSet("favorites", favorites).apply()
                            }) { Text(if (m.id in favorites) "★" else "☆") }
                        }
                    }
                }
            }
        }
    }
}

private fun priceLabel(value: Double): String = when {
    !value.isFinite() || value < 0.0 -> "—"
    value == 0.0 -> "0"
    value < 0.000001 -> "<0.000001"
    else -> String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
}
