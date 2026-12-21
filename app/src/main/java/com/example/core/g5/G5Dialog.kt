package com.example.core.g5

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun G5Dialog(
    selection: G5Selection?,
    profiles: List<G5Profile> = G5Library.profiles,
    loadDraft: suspend (G5Profile) -> String,
    baseName: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onApply: (G5Profile, String) -> Unit,
    onDisable: () -> Unit,
    onChooseBase: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("Todas") }
    var editing by remember { mutableStateOf<G5Profile?>(null) }
    var instructions by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val companies = listOf("Todas") + profiles.map { it.company }.distinct().sorted()
    AlertDialog(
        onDismissRequest = { if (!loading && !busy) onDismiss() },
        title = { Text("Orbit G5") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (editing == null) {
                    Text("Motor actual: $baseName")
                    TextButton(onClick = onChooseBase, enabled = !busy) { Text("Cambiar modelo base") }
                    if (selection != null) Text("Perfil activo: ${selection.profile.name}")
                    OutlinedTextField(query, { query = it }, label = { Text("Buscar perfil") }, singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            TextButton(onClick = { expanded = true }) { Text("Empresa: $company ▾") }
                            DropdownMenu(expanded, { expanded = false }) {
                                companies.forEach { c ->
                                    DropdownMenuItem(text = { Text(c) }, onClick = { company = c; expanded = false })
                                }
                            }
                        }
                    }
                    LazyColumn(Modifier.heightIn(max = 340.dp)) {
                        items(profiles.filter {
                            (company == "Todas" || it.company == company) &&
                                (it.name.contains(query, true) || it.company.contains(query, true))
                        }, key = { it.id }) { p ->
                            Column(Modifier.fillMaxWidth().clickable(enabled = !loading && !busy) {
                                loading = true
                                error = null
                                scope.launch {
                                    try {
                                        instructions = loadDraft(p)
                                        editing = p
                                    } catch (e: CancellationException) { throw e }
                                    catch (e: Exception) { error = e.localizedMessage ?: "Error al cargar la fuente." }
                                    finally { loading = false }
                                }
                            }.padding(vertical = 10.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text("${p.company} · ${p.scope}", style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider()
                        }
                    }
                } else {
                    Text(editing!!.name, style = MaterialTheme.typography.titleMedium)
                    Text("Revisa la fuente antes de activarla. Puede contener herramientas y contexto ajenos al chat.")
                    OutlinedTextField(instructions, { instructions = it },
                        label = { Text("Instrucciones del perfil") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 320.dp),
                        maxLines = 12)
                    Row {
                        TextButton(onClick = { clipboard.getText()?.let { instructions = it.text } }) { Text("Pegar") }
                        TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(instructions)) }) { Text("Copiar") }
                    }
                    TextButton(onClick = { editing = null }) { Text("Volver al catálogo") }
                }
                if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            val p = editing
            if (p != null) TextButton(enabled = instructions.isNotBlank() && !busy, onClick = { onApply(p, instructions) }) {
                Text("Activar perfil")
            } else TextButton(onClick = onDismiss, enabled = !busy && !loading) { Text("Cerrar") }
        },
        dismissButton = {
            if (selection != null && editing == null) TextButton(onClick = onDisable, enabled = !busy && !loading) {
                Text("Desactivar G5")
            }
            if (editing != null && selection?.profile?.id == editing?.id) {
                TextButton(onClick = { instructions = selection!!.instructions }) { Text("Restaurar activo") }
            }
        }
    )
}
