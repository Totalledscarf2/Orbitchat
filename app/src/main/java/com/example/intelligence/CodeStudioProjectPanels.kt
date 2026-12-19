package com.example.intelligence

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.core.local.CodeProjectFiles
import com.example.core.local.OrbitCodeApp
import com.example.core.local.projectFiles

@Composable
internal fun CodeProjectFilesPanel(
    app: OrbitCodeApp, accent: Color, enabled: Boolean,
    onSave: (String, String) -> Unit, onCreate: (String) -> Unit,
    onRename: (String, String) -> Unit, onDelete: (String) -> Unit, onImport: (String, ByteArray) -> Unit,
    onDirtyChanged: (Boolean) -> Unit
) {
    val files = remember(app.htmlCode, app.files) { app.projectFiles() }
    var selected by remember(app.id) { mutableStateOf(CodeProjectFiles.ENTRY) }
    val path = selected.takeIf { it in files } ?: CodeProjectFiles.ENTRY
    var dialog by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var dirty by remember(path) { mutableStateOf(false) }
    var switchTo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(dirty) { onDirtyChanged(dirty) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var assetError by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: error("No se pudo obtener el nombre del archivo.")
                    val safe = name.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(64).let { if (it.startsWith(".")) "asset$it" else it }
                    val assetPath = "assets/$safe"
                    CodeProjectFiles.validatePath(assetPath)
                    require(CodeProjectFiles.isBinary(assetPath)) { "Solo PNG, JPG, WEBP, GIF e ICO." }
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        while (true) {
                            val count = stream.read(chunk)
                            if (count < 0) break
                            require(buffer.size() + count <= CodeProjectFiles.MAX_FILE_BYTES) { "Imagen superior a 1 MB." }
                            buffer.write(chunk, 0, count)
                        }
                        buffer.toByteArray()
                    } ?: error("No se pudo abrir la imagen.")
                    assetPath to bytes
                }
            }
            result.onSuccess { (assetPath, bytes) -> onImport(assetPath, bytes) }.onFailure { assetError = it.message }
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Text("${files.size} archivos", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { picker.launch(arrayOf("image/png", "image/jpeg", "image/gif", "image/webp", "image/x-icon")) }, enabled = enabled && !dirty) { Text("Importar imagen") }
            TextButton(onClick = { input = ""; dialog = "new" }, enabled = enabled && !dirty) { Text("Nuevo") }
            TextButton(onClick = { input = path; dialog = "rename" }, enabled = enabled && !dirty && path != CodeProjectFiles.ENTRY) { Text("Renombrar") }
            TextButton(onClick = { dialog = "delete" }, enabled = enabled && !dirty && path != CodeProjectFiles.ENTRY) { Text("Eliminar") }
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 120.dp)) {
            items(files.keys.sorted()) { name ->
                val depth = name.count { it == '/' }
                TextButton(onClick = {
                    if (name != path) {
                        if (dirty) switchTo = name else selected = name
                    }
                }, modifier = Modifier.fillMaxWidth().padding(start = (depth * 12).coerceAtMost(48).dp)) {
                    Text((if (name == path) "●  " else "○  ") + name, color = if (name == path) accent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        assetError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (dirty) Text("Guarda el archivo antes de salir del editor.", style = MaterialTheme.typography.labelSmall)
        key(path) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (CodeProjectFiles.isBinary(path)) {
                    val bytes = remember(files[path], path) { runCatching { CodeProjectFiles.bytesFor(path, files.getValue(path)) }.getOrNull() }
                    Column {
                        Text("$path · ${bytes?.size ?: 0} bytes")
                        Text("Recurso binario. Úsalo en HTML/CSS y compruébalo en Preview. Para reemplazarlo, elimina el archivo y vuelve a importarlo.", style = MaterialTheme.typography.labelSmall)
                    }
                } else CodeInspectorAndEditorTab(files.getValue(path), accent, { onSave(path, it) }, enabled, path, { dirty = it })
            }
        }
    }
    switchTo?.let { target ->
        AlertDialog(onDismissRequest = { switchTo = null }, title = { Text("Cambios sin guardar") },
            text = { Text("¿Descartar la edición de $path y abrir $target?") },
            confirmButton = { TextButton(onClick = { selected = target; switchTo = null }) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = { switchTo = null }) { Text("Seguir editando") } })
    }
    if (dialog.isNotEmpty()) {
        val valid = runCatching {
            CodeProjectFiles.validatePath(input)
            if (dialog == "new") require(!CodeProjectFiles.isBinary(input))
            if (dialog == "rename") require(CodeProjectFiles.isBinary(path) == CodeProjectFiles.isBinary(input))
        }.isSuccess && input !in files
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text(when (dialog) { "new" -> "Crear archivo"; "rename" -> "Renombrar archivo"; else -> "Eliminar archivo" }) },
            text = {
                if (dialog == "delete") Text("Eliminar $path del proyecto actual. Sus revisiones anteriores se conservan.")
                else OutlinedTextField(input, { input = it }, label = { Text("Ruta relativa (ej. css/main.css)") }, singleLine = true, isError = input.isNotEmpty() && !valid)
            },
            confirmButton = { TextButton(enabled = dialog == "delete" || valid, onClick = {
                when (dialog) { "new" -> onCreate(input); "rename" -> onRename(path, input); "delete" -> onDelete(path) }
                dialog = ""
            }) { Text("Confirmar") } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancelar") } })
    }
}

@Composable
internal fun CodeAgentPanel(
    app: OrbitCodeApp, state: CodeStudioUiState, enabled: Boolean, previewId: String, accent: Color,
    onContextFile: (String, Boolean) -> Unit, onHistory: (Boolean) -> Unit,
    onInstructions: (String) -> Unit, onApply: (Set<String>) -> Unit, onDiscard: () -> Unit
) {
    val files = remember(app.htmlCode, app.files) { app.projectFiles() }
    val proposal = remember(app.pendingProposal) { app.pendingProposal?.let { runCatching { CodeProposal.decode(it) }.getOrNull() } }
    var selected by remember(app.pendingProposal) { mutableStateOf(proposal?.operations?.map { it.path }?.toSet().orEmpty()) }
    var showContext by remember { mutableStateOf(false) }
    var showInstructions by remember { mutableStateOf(false) }
    var instructions by remember(app.agentInstructions) { mutableStateOf(app.agentInstructions) }
    var diffPath by remember(app.pendingProposal) { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var previewFiles by remember(app.pendingProposal) { mutableStateOf<Map<String, String>?>(null) }
    var previewErrors by remember(app.pendingProposal) { mutableStateOf<List<String>>(emptyList()) }
    var previewReload by remember { mutableIntStateOf(0) }
    val textPaths = files.keys.filterNot { CodeProjectFiles.isBinary(it) }.toSet()
    val selectedCount = (state.contextFiles ?: textPaths).intersect(textPaths).size
    val listState = rememberLazyListState()
    LaunchedEffect(app.agentHistory.size, app.pendingProposal) {
        val count = listState.layoutInfo.totalItemsCount
        if (count > 0) listState.scrollToItem(count - 1)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showContext = true }) { Text("Contexto $selectedCount/${textPaths.size}") }
            TextButton(onClick = { showInstructions = true }) { Text("Instrucciones") }
            Text("${app.agentHistory.size} mensajes", style = MaterialTheme.typography.labelSmall)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
            if (app.agentHistory.isEmpty()) item { Text("Pide un cambio, un plan o una explicación sobre este proyecto.") }
            items(app.agentHistory) { turn ->
                Surface(color = if (turn.role == "user") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(when (turn.role) { "user" -> "Tú"; "assistant" -> "Agente"; else -> "Code Studio" }, style = MaterialTheme.typography.labelMedium)
                        Text(turn.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (proposal != null) {
                item {
                    Text("Revisar cambios · ${proposal.operations.size} archivos", style = MaterialTheme.typography.titleMedium)
                    Text(proposal.summary)
                    if (proposal.plan.isNotEmpty()) Text(proposal.plan.joinToString("\n") { "• $it" })
                    val result = remember(proposal, files, selected) { runCatching { CodeProposal.apply(files, proposal, selected) } }
                    val warnings = remember(result) { result.getOrNull()?.let(::diagnoseCodeProject).orEmpty() }
                    result.exceptionOrNull()?.let { Text(it.message.orEmpty(), color = MaterialTheme.colorScheme.error) }
                    warnings.take(5).forEach { Text("${it.path}:${it.line} · ${it.message}", style = MaterialTheme.typography.labelSmall) }
                    if (warnings.size > 5) Text("${warnings.size} avisos en total.", style = MaterialTheme.typography.labelSmall)
                    Row {
                        TextButton(onClick = { selected = proposal.operations.map { it.path }.toSet() }, enabled = enabled) { Text("Seleccionar todos") }
                        TextButton(onClick = { selected = emptySet() }, enabled = enabled) { Text("Ninguno") }
                    }
                }
                items(proposal.operations, key = { it.path }) { op ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = op.path in selected, enabled = enabled, onCheckedChange = { checked -> selected = if (checked) selected + op.path else selected - op.path })
                        Column(Modifier.weight(1f)) { Text(op.path); Text(op.action, style = MaterialTheme.typography.labelSmall) }
                        TextButton(onClick = { diffPath = op.path }) { Text("Diff") }
                    }
                }
                item {
                    val valid = remember(proposal, selected, files) { runCatching { CodeProposal.apply(files, proposal, selected) }.isSuccess }
                    TextButton(onClick = {
                        previewFiles = CodeProposal.apply(files, proposal, selected)
                        previewErrors = emptyList()
                    }, enabled = valid && selected.isNotEmpty() && enabled) { Text("Probar selección en sandbox") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { onApply(selected) }, enabled = enabled && selected.isNotEmpty() && valid, modifier = Modifier.weight(1f)) { Text("Aplicar ${selected.size}") }
                        TextButton(onClick = { confirmDiscard = true }, enabled = enabled) { Text("Descartar") }
                    }
                }
            } else if (app.pendingProposal != null) item {
                Text("Propuesta ilegible; puedes descartarla sin alterar archivos.", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { confirmDiscard = true }, enabled = enabled) { Text("Descartar propuesta") }
            }
        }
    }
    if (showContext) AlertDialog(onDismissRequest = { showContext = false }, title = { Text("Contexto del agente") },
        text = { Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
            Text("Solo estos archivos y el historial elegido se enviarán al modelo. El listado de rutas y las instrucciones del proyecto siempre se incluyen.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(state.includeAgentHistory, onHistory, enabled = enabled); Text("Incluir conversación")
            }
            textPaths.sorted().forEach { path ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(path in (state.contextFiles ?: files.keys), { onContextFile(path, it) }, enabled = enabled)
                    Text(path, style = MaterialTheme.typography.bodySmall)
                }
            }
        } }, confirmButton = { TextButton(onClick = { showContext = false }) { Text("Listo") } })
    if (showInstructions) AlertDialog(onDismissRequest = { showInstructions = false }, title = { Text("Instrucciones del proyecto") },
        text = { OutlinedTextField(instructions, { instructions = it }, label = { Text("Reglas, objetivos y convenciones") }, minLines = 4, maxLines = 12) },
        confirmButton = { TextButton(onClick = { onInstructions(instructions); showInstructions = false }, enabled = enabled && instructions.length <= 12000) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = { showInstructions = false }) { Text("Cancelar") } })
    diffPath?.let { path ->
        val operation = proposal?.operations?.firstOrNull { it.path == path }
        if (operation != null) {
            val diff = remember(operation, files) { codeStudioDiff(files[path], operation.content).lines() }
            AlertDialog(onDismissRequest = { diffPath = null }, title = { Text(path) },
                text = { LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(diff) { line ->
                        Text(line, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                            color = when { line.startsWith("+") -> Color(0xFF238B57); line.startsWith("-") -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurface },
                            modifier = Modifier.horizontalScroll(rememberScrollState()))
                    }
                } }, confirmButton = { TextButton(onClick = { diffPath = null }) { Text("Cerrar") } })
        }
    }
    previewFiles?.let { candidate ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { previewFiles = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(8.dp)) {
                    Row {
                        Text("Prueba sin guardar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { previewFiles = null }) { Text("Cerrar") }
                    }
                    Box(Modifier.weight(1f)) {
                        CodeStudioPreviewPanel("$previewId:proposal:${CodeProjectFiles.snapshotHash(candidate)}", candidate, previewReload,
                            previewErrors, false, accent, { previewReload++ }, { msg -> previewErrors = (previewErrors + msg).distinct().takeLast(20) },
                            {}, {}, {}, readOnly = true)
                    }
                    if (previewErrors.isNotEmpty()) Text(previewErrors.last(), color = MaterialTheme.colorScheme.error, maxLines = 3)
                }
            }
        }
    }
    if (confirmDiscard) AlertDialog(onDismissRequest = { confirmDiscard = false }, title = { Text("¿Descartar propuesta?") },
        text = { Text("No se modificará ningún archivo.") },
        confirmButton = { TextButton(onClick = { confirmDiscard = false; onDiscard() }) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Cancelar") } })
}

@Composable
internal fun CodeDoctorPanel(app: OrbitCodeApp, console: List<String>, enabled: Boolean, onRepair: (String) -> Unit) {
    val checks = remember(app.htmlCode, app.files) { diagnoseCodeProject(app.projectFiles()) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Code Doctor", style = MaterialTheme.typography.titleLarge) }
        item { Text("Diagnóstico estático · ${checks.size} avisos. No sustituye una prueba de ejecución.") }
        items(checks) { diagnostic ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("${diagnostic.path}:${diagnostic.line}", fontFamily = FontFamily.Monospace)
                    Text(diagnostic.message)
                }
            }
        }
        item { Text("Consola de la última vista previa · ${console.size} mensajes") }
        items(console) { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
        if (checks.isEmpty() && console.isEmpty()) item { Text("No se encontraron avisos en las comprobaciones disponibles.") }
        if (checks.isNotEmpty() || console.isNotEmpty()) item {
            Button(onClick = { onRepair("Diagnostica y propón una reparación selectiva sin cambiar la interfaz ni la funcionalidad no relacionada.\n" +
                checks.joinToString("\n") { "${it.path}:${it.line}: ${it.message}" } + "\nConsola:\n" + console.joinToString("\n")) },
                enabled = enabled && app.pendingProposal == null) { Text("Proponer reparación con IA") }
        }
    }
}
