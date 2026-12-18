package com.example.atelier

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class EmpireTab(val label: String) {
    GALLERY("Galería"), COLLECTIONS("Colecciones"), AGENT("Agente"), IDENTITY("Identidad"), ECOSYSTEM("Ecosistema")
}

@Composable
fun AtelierEmpireStudio(
    vm: AtelierViewModel,
    saved: List<AestheticPackage>,
    onPreview: (AestheticPackage) -> Unit,
    onWallpaper: (AestheticPackage) -> Unit,
    onPoster: (AestheticPackage) -> Unit,
    onCodeStudio: (AestheticPackage) -> Unit,
    modifier: Modifier = Modifier
) {
    val collection by vm.collection.collectAsStateWithLifecycle()
    val gallery by vm.gallery.collectAsStateWithLifecycle()
    val report by vm.agentReport.collectAsStateWithLifecycle()
    val busy by vm.empireBusy.collectAsStateWithLifecycle()
    val accent = LocalOrbitAesthetic.current.departmentAccents.atelier
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val all = (saved + AestheticCatalog.builtInPackages).distinctBy { it.id }
    var tab by rememberSaveable { mutableStateOf(EmpireTab.GALLERY) }
    var selectedId by rememberSaveable { mutableStateOf("") }
    val selected = all.firstOrNull { it.id == selectedId } ?: all.firstOrNull()
    var group by rememberSaveable { mutableStateOf("") }
    var brief by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var exportText by remember { mutableStateOf("") }
    var exportName by remember { mutableStateOf("atelier.json") }
    var submitConfirm by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            val content = exportText
            scope.launch {
                fileError = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                            ?: error("No output")
                    }.exceptionOrNull()?.let { "No se pudo exportar el archivo." }
                }
            }
        }
    }
    fun exportFile(name: String, content: String) {
        exportText = content
        exportName = name
        export.launch(name)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(4096)
                        while (bytes.size() <= AtelierPortable.MAX_BYTES) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            bytes.write(buffer, 0, n)
                        }
                        require(bytes.size() <= AtelierPortable.MAX_BYTES)
                        bytes.toString("UTF-8")
                    } ?: error("No input")
                }
            }
            result.onSuccess { vm.importEmpirePackage(it) }.onFailure { fileError = "Archivo inválido o demasiado grande." }
        }
    }
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Atelier Empire", style = MaterialTheme.typography.headlineSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmpireTab.entries.forEach { t -> OrbitFilterChip(tab == t, { tab = t }, t.label, accent = accent) }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                fileError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        when (tab) {
            EmpireTab.GALLERY -> {
                item {
                    OrbitPanel(accentColor = accent) {
                        Text("Galería pública", style = MaterialTheme.typography.titleMedium)
                        Text("Requiere sesión y Firebase configurado. Las propuestas pasan por moderación.")
                        TextButton(onClick = vm::refreshGallery, enabled = !busy) { Text("Actualizar galería") }
                        TextButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                            Text("Importar paquete JSON")
                        }
                    }
                }
                items(gallery, key = { it.id }) { entry ->
                    val json = remember(entry) { runCatching { org.json.JSONObject(entry.payload) }.getOrNull() }
                    if (json != null) OrbitPanel(accentColor = accent) {
                        Text(json.optString("name", "Estética"), style = MaterialTheme.typography.titleMedium)
                        Text(json.optString("subtitle"))
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton(onClick = { vm.installGalleryEntry(entry.payload) }, enabled = !busy) { Text("Guardar copia") }
                            (1..5).forEach { stars ->
                                TextButton(onClick = { vm.rateGallery(entry.id, stars) }, enabled = !busy) { Text("$stars★") }
                            }
                        }
                    }
                }
            }
            EmpireTab.COLLECTIONS -> {
                item { Text("Biblioteca y colecciones locales", style = MaterialTheme.typography.titleMedium) }
                item { OrbitAdaptiveTextField(group, { group = it.take(60) }, label = "Nombre de colección", modifier = Modifier.fillMaxWidth()) }
                items(all, key = { it.id }) { pkg ->
                    OrbitPanel(accentColor = accent) {
                        Text(pkg.name, style = MaterialTheme.typography.titleMedium)
                        Text(collection.groups[pkg.id] ?: "Sin colección")
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton(onClick = { vm.updateCollection(pkg.id, toggleFavorite = true) }, enabled = !busy) {
                                Text(if (pkg.id in collection.favorites) "Quitar favorito" else "Favorito")
                            }
                            TextButton(onClick = { vm.updateCollection(pkg.id, group) }, enabled = !busy && group.isNotBlank()) { Text("Asignar") }
                            TextButton(onClick = { vm.updateCollection(pkg.id, "") }, enabled = !busy) { Text("Quitar grupo") }
                            TextButton(onClick = { onPreview(pkg) }) { Text("Vista previa") }
                        }
                    }
                }
            }
            EmpireTab.AGENT -> item {
                OrbitPanel(accentColor = accent) {
                    Text("Colectivo creativo", style = MaterialTheme.typography.titleMedium)
                    Text("Director de arte, diseñador y auditor trabajan en tres pasos.")
                    OrbitAdaptiveTextField(brief, { brief = it.take(4000) }, label = "Brief", modifier = Modifier.fillMaxWidth())
                    OrbitAdaptiveTextField(model, { model = it.trim().take(200) }, label = "ID OpenRouter (vacío = Gemini)", singleLine = true, modifier = Modifier.fillMaxWidth())
                    OrbitActionButton("Ejecutar colectivo", onClick = { vm.runCreativeCollective(brief, model) },
                        enabled = !busy && brief.isNotBlank(), accent = accent)
                    report?.let {
                        Text("Dirección", style = MaterialTheme.typography.titleSmall); Text(it.direction)
                        Text("Diseño", style = MaterialTheme.typography.titleSmall); Text(it.design)
                        Text("Auditoría", style = MaterialTheme.typography.titleSmall); Text(it.audit)
                        TextButton(onClick = vm::useAgentReport, enabled = !busy) { Text("Enviar brief a Canvas") }
                    }
                }
            }
            EmpireTab.IDENTITY, EmpireTab.ECOSYSTEM -> {
                item {
                    OrbitPanel(accentColor = accent) {
                        Text("Seleccionar estética", style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            all.forEach { pkg -> OrbitFilterChip(selected?.id == pkg.id, { selectedId = pkg.id }, pkg.name, accent = accent) }
                        }
                    }
                }
                selected?.let { pkg ->
                    if (tab == EmpireTab.IDENTITY) item {
                        OrbitPanel(accentColor = accent) {
                            Text("Identidad · ${pkg.name}", style = MaterialTheme.typography.titleMedium)
                            Text(AtelierPortable.css(pkg))
                            TextButton(onClick = { exportFile("atelier-tokens.css", AtelierPortable.css(pkg)) }) { Text("Exportar CSS") }
                            TextButton(onClick = { exportFile("atelier-package.json", AtelierPortable.encode(pkg)) }) { Text("Exportar paquete JSON") }
                            TextButton(onClick = { submitConfirm = true }, enabled = !busy) { Text("Enviar a galería pública") }
                        }
                    } else item {
                        OrbitPanel(accentColor = accent) {
                            Text("Enviar a otros estudios", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onWallpaper(pkg) }) { Text("Wallpapers Studio") }
                            TextButton(onClick = { onPoster(pkg) }) { Text("Posters Studio") }
                            TextButton(onClick = { onCodeStudio(pkg) }) { Text("Abrir Intelligence / Code Studio") }
                            TextButton(onClick = { exportFile("atelier-handoff.json", AtelierPortable.workflow(pkg)) }) {
                                Text("Exportar receta de integración")
                            }
                        }
                    }
                }
            }
        }
    }
    if (submitConfirm && selected != null) AlertDialog(
        onDismissRequest = { submitConfirm = false },
        title = { Text("¿Enviar a moderación?") },
        text = { Text("Se enviarán los tokens y la descripción de ${selected.name} a Firebase. Las imágenes privadas se excluyen.") },
        confirmButton = { TextButton(onClick = { vm.submitGallery(selected); submitConfirm = false }) { Text("Enviar") } },
        dismissButton = { TextButton(onClick = { submitConfirm = false }) { Text("Cancelar") } }
    )
}
