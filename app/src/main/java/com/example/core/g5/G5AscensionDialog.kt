package com.example.core.g5

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

data class G5ArenaRound(val prompt: String, val a: String, val b: String, val profileIsA: Boolean,
                        val model: String, val estimatedUsd: Double, val voted: Boolean = false)

@Composable
fun G5AscensionDialog(
    settings: G5Behavior, selection: G5Selection?, versions: List<String>, usage: List<org.json.JSONObject>,
    round: G5ArenaRound?, busy: Boolean, message: String?,
    onDismiss: () -> Unit, onSave: (G5Behavior) -> Unit, onRun: (String) -> Unit,
    onVote: (String) -> Unit, onRestore: (String) -> Unit, onImport: (String) -> Unit,
    onUseLocal: (G5Behavior) -> Unit, onCancelLab: () -> Unit
) {
    var tab by remember { mutableStateOf("Studio") }
    var draft by remember(settings) { mutableStateOf(settings) }
    var prompt by remember { mutableStateOf("") }
    var budgetText by remember(settings.budgetUsd) { mutableStateOf(settings.budgetUsd.toString()) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var community by remember { mutableStateOf<List<G5CommunityEntry>?>(null) }
    var communityError by remember { mutableStateOf<String?>(null) }
    var loadingCommunity by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<G5CommunityEntry?>(null) }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text("G5 · Ascension") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row { listOf("Studio", "Lab", "Arena").forEach {
                    TextButton(onClick = { tab = it }) { Text(if (tab == it) "• $it" else it) }
                } }
                Row { listOf("Economics", "Local", "Comunidad").forEach {
                    TextButton(onClick = { tab = it }) { Text(if (tab == it) "• $it" else it) }
                } }
                when (tab) {
                    "Studio" -> {
                        Text("Calibración del perfil activo")
                        Text("Las fuentes extensas se limitan a 48.000 caracteres al ejecutarse. Los originales siguen disponibles para edición.")
                        OutlinedTextField(draft.tone, { draft = draft.copy(tone = it) }, label = { Text("Tono y estilo") })
                        OutlinedTextField(draft.examples, { draft = draft.copy(examples = it) }, label = { Text("Ejemplos de respuesta") })
                        OutlinedTextField(draft.secondaryId, { draft = draft.copy(secondaryId = it.trim()) }, label = { Text("ID OpenRouter alternativo") })
                        Row {
                            Switch(draft.adaptive, { draft = draft.copy(adaptive = it) })
                            Text("Enrutamiento adaptativo")
                        }
                        Text("En OpenRouter, usa el alternativo en solicitudes largas si su coste estimado cabe en el presupuesto. Los modelos locales permanecen locales.")
                        Row {
                            Switch(draft.integrations, { draft = draft.copy(integrations = it) })
                            Text("Aplicar estilo a Code Studio y Atelier")
                        }
                        Button(onClick = { onSave(draft) }, enabled = !busy) { Text("Guardar configuración") }
                        Text("Versiones del perfil")
                        if (versions.isEmpty()) Text("Sin versiones guardadas.")
                        versions.forEachIndexed { i, v ->
                            TextButton(onClick = { onRestore(v) }, enabled = !busy) { Text("Restaurar versión ${i + 1}") }
                        }
                    }
                    "Lab", "Arena" -> {
                        Text(if (tab == "Lab") "Compara el modelo base con el mismo modelo usando G5." else
                            "Comparación ciega. Tu voto revela qué respuesta usó G5.")
                        OutlinedTextField(prompt, { prompt = it }, label = { Text("Solicitud de prueba") })
                        Text("Presupuesto estimado por prueba: ${draft.budgetUsd} USD")
                        Button(onClick = { onSave(draft); onRun(prompt) }, enabled = !busy && selection != null && prompt.isNotBlank()) {
                            Text("Ejecutar dos respuestas")
                        }
                        if (busy) TextButton(onClick = onCancelLab) { Text("Cancelar prueba") }
                        if (selection == null) Text("Activa un perfil G5 primero.")
                        round?.let { r ->
                            Text("A", style = MaterialTheme.typography.titleMedium); Text(r.a.take(12000))
                            Text("B", style = MaterialTheme.typography.titleMedium); Text(r.b.take(12000))
                            if (tab == "Arena" && !r.voted) Row {
                                listOf("A", "Empate", "B").forEach { TextButton(onClick = { onVote(it) }) { Text(it) } }
                            }
                            if (tab == "Lab" || r.voted) {
                                Text("G5: ${if (r.profileIsA) "A" else "B"} · ${r.model}")
                                Text("Longitud A ${r.a.length} · B ${r.b.length} caracteres")
                                Text("Coste estimado máximo previo: ${r.estimatedUsd} USD")
                            }
                        }
                    }
                    "Economics" -> {
                        OutlinedTextField(budgetText, { value ->
                            budgetText = value
                            value.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }?.let { draft = draft.copy(budgetUsd = it) }
                        }, label = { Text("Presupuesto USD por prueba o ruta") })
                        Button(onClick = { onSave(draft) }) { Text("Guardar presupuesto") }
                        Text("Últimas ${usage.size} respuestas registradas")
                        Text("Tokens: ${usage.sumOf { it.optLong("tokens") }}")
                        Text("Coste registrado: ${"%.4f".format(usage.sumOf { it.optDouble("cost", 0.0) })} USD")
                        usage.take(12).forEach { Text("${it.optString("model")} · ${it.optLong("tokens")} tokens") }
                    }
                    "Local" -> {
                        Text("Servidor OpenAI compatible con streaming SSE")
                        OutlinedTextField(draft.localUrl, { draft = draft.copy(localUrl = it) }, label = { Text("URL local /v1") })
                        OutlinedTextField(draft.localModel, { draft = draft.copy(localModel = it) }, label = { Text("Nombre del modelo") })
                        Button(onClick = { onUseLocal(draft) }, enabled = !busy) { Text("Usar modelo local") }
                        Text("En Android, localhost apunta al teléfono. Usa la IP privada del equipo si el servidor está en otro dispositivo.")
                    }
                    "Comunidad" -> {
                        Text("Catálogo público de perfiles. Revisa cada perfil antes de importarlo.")
                        Button(enabled = !loadingCommunity, onClick = {
                            scope.launch {
                                loadingCommunity = true
                                communityError = null
                                try { community = G5CommunityCatalog.fetch() }
                                catch (e: CancellationException) { throw e }
                                catch (e: Exception) { communityError = e.localizedMessage ?: "No se pudo cargar el catálogo." }
                                finally { loadingCommunity = false }
                            }
                        }) { Text(if (loadingCommunity) "Cargando..." else "Actualizar catálogo") }
                        communityError?.let { Text(it) }
                        community?.let { entries ->
                            if (entries.isEmpty()) Text("Aún no hay perfiles comunitarios publicados.")
                            entries.forEach { entry ->
                                TextButton(onClick = { preview = entry }) { Text(entry.name) }
                            }
                        }
                        Text("También puedes compartir o importar un perfil JSON mediante el portapapeles.")
                        TextButton(enabled = selection != null, onClick = {
                            selection?.let { clipboard.setText(AnnotatedString(exportG5Profile(it))) }
                        }) { Text("Copiar perfil activo") }
                        TextButton(onClick = { clipboard.getText()?.let { onImport(it.text) } }, enabled = !busy) { Text("Importar desde portapapeles") }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                message?.let { Text(it) }
            }
        }, confirmButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cerrar") } })
    preview?.let { entry ->
        AlertDialog(onDismissRequest = { preview = null }, title = { Text(entry.name) },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    if (entry.source.isNotBlank()) Text("Fuente declarada: ${entry.source}")
                    Text(org.json.JSONObject(entry.json).optString("instructions"))
                }
            }, confirmButton = {
                TextButton(onClick = { onImport(entry.json); preview = null }, enabled = !busy) { Text("Importar") }
            }, dismissButton = { TextButton(onClick = { preview = null }) { Text("Cancelar") } })
    }
}
