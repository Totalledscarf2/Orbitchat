package com.example.intelligence

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.buttonShape
import com.example.atelier.cardShape
import com.example.atelier.chipShape
import com.example.core.local.OrbitCodeApp
import com.example.core.local.OrbitCodeAppVersion
import com.example.core.network.AiModelDescriptor
import com.example.customization.LocalOrbitProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CodeStudioScreen(
    viewModel: CodeStudioViewModel,
    onRefreshCatalog: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenLab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val accent = aes.departmentAccents.intelligence
    val context = LocalContext.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val handoff by viewModel.atelierHandoff.collectAsStateWithLifecycle()
    val savedApps by viewModel.savedApps.collectAsStateWithLifecycle()
    val models by viewModel.catalogModels.collectAsStateWithLifecycle()

    val activeApp = remember(savedApps, uiState.selectedAppId) {
        savedApps.firstOrNull { it.id == uiState.selectedAppId }
    }

    var githubPublishHtml by remember { mutableStateOf<String?>(null) }
    githubPublishHtml?.let { html ->
        GitHubHtmlPublishDialog(html = html, onDismiss = { githubPublishHtml = null })
    }
    var showGitHubImport by remember { mutableStateOf(false) }
    if (showGitHubImport) {
        GitHubHtmlImportDialog(
            onImport = { name, content -> viewModel.importHtmlApp(name, content, fromGitHub = true); showGitHubImport = false },
            onDismiss = { showGitHubImport = false }
        )
    }

    var showModelDialog by remember { mutableStateOf(false) }
    var showGenerationSettings by remember { mutableStateOf(false) }
    var appToDelete by remember { mutableStateOf<OrbitCodeApp?>(null) }

    val importHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val rawName = uri.lastPathSegment?.substringAfterLast('/') ?: "app_importada.html"
                viewModel.importHtmlApp(rawName, text)
            }.onFailure {
                Toast.makeText(context, "No se pudo leer el archivo HTML", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val html = activeApp?.htmlCode
        if (uri != null && !html.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(html) }
                Toast.makeText(context, "App exportada en HTML", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Error al exportar archivo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler(enabled = activeApp != null) {
        viewModel.closeWorkspaceToMyApps()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = g.screenPaddingDp.coerceIn(10, 22).dp)
    ) {
        Spacer(Modifier.height(6.dp))

        if (activeApp == null) {
            CodeStudioHomeContent(
                uiState = uiState,
                savedApps = savedApps,
                accent = accent,
                onPickModel = { if (!uiState.isGenerating) showModelDialog = true },
                onGenerationSettings = { if (!uiState.isGenerating && !uiState.isResolvingModel) showGenerationSettings = true },
                onStopGeneration = viewModel::stopGeneration,
                onToggleInheritAesthetic = viewModel::setInheritActiveAesthetic,
                onCreateApp = { prompt ->
                    viewModel.createNewApp(prompt, handoff ?: aes)
                },
                handoffName = handoff?.name,
                onClearHandoff = viewModel::clearAtelierHandoff,
                onOpenApp = { app -> viewModel.openApp(app.id, 0) },
                onDuplicateApp = viewModel::duplicateApp,
                onDeleteApp = { appToDelete = it },
                onImportHtml = { importHtmlLauncher.launch(arrayOf("text/html", "text/plain")) },
                onImportGitHub = { showGitHubImport = true },
                onOpenChat = onOpenChat,
                onOpenLab = onOpenLab,
                onClearNotices = viewModel::clearNotices,
                onRetry = viewModel::retryLastGeneration,
                modifier = Modifier.weight(1f)
            )
        } else {
            TextButton(onClick = { githubPublishHtml = activeApp.htmlCode }, enabled = !uiState.isGenerating && !uiState.isCommitting && activeApp.htmlCode.isNotBlank()) {
                Text("Subir HTML a GitHub")
            }
            CodeAppWorkspaceContent(
                app = activeApp,
                uiState = uiState,
                accent = accent,
                onBackToMyApps = { viewModel.closeWorkspaceToMyApps() },
                onSelectTab = viewModel::setWorkspaceTab,
                onPickModel = { if (!uiState.isGenerating) showModelDialog = true },
                onGenerationSettings = { if (!uiState.isGenerating && !uiState.isResolvingModel) showGenerationSettings = true },
                onStopGeneration = viewModel::stopGeneration,
                onReloadPreview = viewModel::reloadPreview,
                onConsoleError = viewModel::reportConsoleError,
                onFixConsoleErrors = { viewModel.fixConsoleErrors(aes) },
                onIterate = { prompt -> viewModel.iterateOnActiveApp(prompt, aes) },
                onSaveManualCode = viewModel::updateManualCode,
                onRestoreVersion = viewModel::restoreVersion,
                onRenameApp = viewModel::renameActiveApp,
                onExportHtml = {
                    val safeSlug = activeApp.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "orbit_app" }
                    exportHtmlLauncher.launch("$safeSlug.html")
                },
                onClearNotices = viewModel::clearNotices,
                onRetry = viewModel::retryLastGeneration,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showModelDialog) {
        com.example.core.ui.OrbitModelPicker(
            selectedId = uiState.selectedModel.id,
            onSelect = { id -> viewModel.selectModelId(id); showModelDialog = false },
            loadModels = viewModel::loadModels,
            textOnly = true,
            enabled = !uiState.isGenerating,
            dialogOnly = true,
            onDismiss = { showModelDialog = false }
        )
    }

    if (showGenerationSettings) {
        CodeStudioGenerationSettingsDialog(
            state = uiState,
            onApply = { temp, tokens, inherit ->
                viewModel.updateGenerationSettings(temp, tokens, inherit)
                showGenerationSettings = false
            },
            onDismiss = { showGenerationSettings = false }
        )
    }

    appToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { appToDelete = null },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Eliminar \"${target.title}\"?", color = c.textPrimary) },
            text = { Text("Se borrará esta app y su historial de versiones de Mis Apps.", color = c.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteApp(target.id)
                        appToDelete = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { appToDelete = null }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun CodeStudioHomeContent(
    uiState: CodeStudioUiState,
    savedApps: List<OrbitCodeApp>,
    accent: Color,
    onPickModel: () -> Unit,
    onGenerationSettings: () -> Unit,
    onStopGeneration: () -> Unit,
    onToggleInheritAesthetic: (Boolean) -> Unit,
    onCreateApp: (String) -> Unit,
    handoffName: String?,
    onClearHandoff: () -> Unit,
    onOpenApp: (OrbitCodeApp) -> Unit,
    onDuplicateApp: (OrbitCodeApp) -> Unit,
    onDeleteApp: (OrbitCodeApp) -> Unit,
    onImportHtml: () -> Unit,
    onImportGitHub: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenLab: () -> Unit,
    onClearNotices: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var promptDraft by rememberSaveable { mutableStateOf("") }
    var searchFilter by rememberSaveable { mutableStateOf("") }

    val filteredApps = remember(savedApps, searchFilter) {
        val q = searchFilter.trim().lowercase()
        if (q.isBlank()) savedApps
        else savedApps.filter {
            it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.aestheticName.lowercase().contains(q)
        }
    }

    val starterTemplates = listOf(
        "Pomodoro visual con temporizador circular y lista de tareas",
        "Tracker de hábitos diarios con racha y estadísticas semanales",
        "Calculadora retro interactiva con historial de operaciones",
        "Mini juego arcade espacial en Canvas con puntuación",
        "Dashboard de gastos personales con gráfica de barras SVG",
        "Bloc de notas rápido con etiquetas y modo lectura"
    )

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar matching Intelligence modes
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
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
                        Icon(Icons.Default.Code, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        Column {
                            Text(
                                text = if (aes.typography.uppercaseHeaders) "CODE STUDIO" else "Code Studio",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.textPrimary
                            )
                            Text(
                                text = "Crea apps web interactivas y guárdalas en Mis Apps",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OrbitFilterChip(
                            selected = false,
                            onClick = onOpenChat,
                            label = "Chat",
                            accent = c.primary
                        )
                        OrbitFilterChip(
                            selected = false,
                            onClick = onOpenLab,
                            label = "Lab",
                            accent = c.secondary
                        )
                    }
                }
            }
        }

        uiState.statusMessage?.let { msg ->
            item {
                OrbitPanel(accentColor = accent, contentPadding = PaddingValues(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = accent, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClearNotices) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = accent)
                        }
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            item {
                OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        if (uiState.canRetryGeneration) TextButton(onClick = onRetry) { Text("Reintentar") }
                        IconButton(onClick = onClearNotices) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar error", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (handoffName != null) {
            item {
                OrbitPanel(accentColor = accent) {
                    Text("Identidad de Atelier · $handoffName")
                    TextButton(onClick = onClearHandoff) { Text("Quitar identidad") }
                }
            }
        }
        // Section 1: "Crear nueva app" (Google AI Studio prompt builder)
        item {
            OrbitPanel(accentColor = accent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (aes.typography.uppercaseHeaders) "CREAR NUEVA APP" else "Crear nueva app",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(aes.chipShape())
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.45f), aes.chipShape())
                            .clickable(role = Role.Button, onClick = onPickModel)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = uiState.selectedModel.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Cambiar modelo", tint = accent, modifier = Modifier.size(14.dp))
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Describe lo que quieres construir. ORBIT genera el código completo, abre la vista previa en vivo y guarda tu proyecto en Mis Apps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )

                Spacer(Modifier.height(10.dp))
                OrbitAdaptiveTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    placeholder = "Ej: Crea un temporizador Pomodoro con ciclos de 25/5 min, estadísticas del día y lista de tareas...",
                    modifier = Modifier.fillMaxWidth().testTag("code_studio_new_app_input"),
                    maxLines = 5
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Heredar estética (${aes.name})", style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                        Text("Aplica los colores, bordes y ambiente de tu estética activa.", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    }
                    Switch(
                        checked = uiState.inheritActiveAesthetic,
                        onCheckedChange = onToggleInheritAesthetic,
                        enabled = !uiState.isGenerating && !uiState.isResolvingModel
                    )
                }

                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onGenerationSettings, enabled = !uiState.isGenerating && !uiState.isResolvingModel) {
                    Text("Parámetros · ${uiState.maxTokens} tokens · T ${"%.2f".format(uiState.temperature)}")
                }
                Text("PLANTILLAS RÁPIDAS", style = MaterialTheme.typography.labelSmall, color = accent)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    starterTemplates.forEach { sample ->
                        OrbitFilterChip(
                            selected = false,
                            onClick = { promptDraft = sample },
                            label = sample.take(30) + "...",
                            accent = accent
                        )
                    }
                }

                if (uiState.isGenerating) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(aes.chipShape()),
                        color = accent
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = uiState.generationStage ?: "Escribiendo aplicación...",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    CodeStudioGenerationClock(uiState.generationStartedAt)
                    if (uiState.streamingRawOutput.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = uiState.streamingRawOutput.takeLast(180).replace("\n", " "),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (uiState.isGenerating) {
                    TextButton(onClick = onStopGeneration, enabled = !uiState.isCommitting) { Text(if (uiState.isCommitting) "Guardando..." else "Detener generación") }
                }
                Spacer(Modifier.height(12.dp))
                OrbitActionButton(
                    text = if (uiState.isGenerating) "Construyendo app..." else "Crear app",
                    icon = Icons.Default.AutoAwesome,
                    enabled = promptDraft.isNotBlank() && !uiState.isGenerating && !uiState.isResolvingModel && !uiState.modelUnavailable,
                    onClick = { onCreateApp(promptDraft) },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth().testTag("code_studio_create_button")
                )
            }
        }

        // Section 2: "Mis apps" header
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (aes.typography.uppercaseHeaders) "MIS APPS (${savedApps.size})" else "Mis apps (${savedApps.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.textPrimary
                )
                OutlinedButton(
                    onClick = onImportHtml,
                    shape = aes.chipShape()
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Importar .html")
                }
            }
        }

        item {
            OutlinedButton(onClick = onImportGitHub, enabled = !uiState.isGenerating, modifier = Modifier.fillMaxWidth().testTag("code_studio_import_github")) {
                Text("Importar HTML desde GitHub")
            }
        }

        if (savedApps.size >= 4) {
            item {
                OrbitAdaptiveTextField(
                    value = searchFilter,
                    onValueChange = { searchFilter = it },
                    placeholder = "Buscar en Mis apps...",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                OrbitPanel {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (savedApps.isEmpty()) "Aún no tienes apps guardadas" else "Sin resultados",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = if (savedApps.isEmpty()) {
                                    "Describe una idea arriba o toca una plantilla para verla funcionando al instante."
                                } else {
                                    "Prueba otro término de búsqueda."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            items(filteredApps, key = { it.id }) { app ->
                MyAppCard(
                    app = app,
                    accent = accent,
                    onOpen = { onOpenApp(app) },
                    onDuplicate = { onDuplicateApp(app) },
                    onDelete = { onDeleteApp(app) }
                )
            }
        }
    }
}

@Composable
private fun MyAppCard(
    app: OrbitCodeApp,
    accent: Color,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val dateLabel = remember(app.updatedAtMillis) {
        SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(app.updatedAtMillis))
    }

    OrbitPanel(
        accentColor = accent,
        onClick = onOpen,
        modifier = Modifier.testTag("code_studio_app_card_${app.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "v${app.versions.maxOfOrNull { it.versionNumber } ?: 1} · ${app.aestheticName} · $dateLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            IconButton(onClick = onDuplicate) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicar app", tint = c.textSecondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar app", tint = MaterialTheme.colorScheme.error)
            }
        }

        if (app.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.description,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${app.modelName} · ${app.htmlCode.lines().size} líneas",
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(aes.chipShape())
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.55f), aes.chipShape())
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Abrir app", style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}

@Composable
private fun CodeAppWorkspaceContent(
    app: OrbitCodeApp,
    uiState: CodeStudioUiState,
    accent: Color,
    onBackToMyApps: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onPickModel: () -> Unit,
    onGenerationSettings: () -> Unit,
    onStopGeneration: () -> Unit,
    onReloadPreview: () -> Unit,
    onConsoleError: (String) -> Unit,
    onFixConsoleErrors: () -> Unit,
    onIterate: (String) -> Unit,
    onSaveManualCode: (String) -> Unit,
    onRestoreVersion: (OrbitCodeAppVersion) -> Unit,
    onRenameApp: (String) -> Unit,
    onExportHtml: () -> Unit,
    onClearNotices: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var iterateDraft by rememberSaveable(app.id) { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Workspace header bar
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBackToMyApps,
                    modifier = Modifier.testTag("code_workspace_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a Mis apps", tint = c.textPrimary)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showRenameDialog = true }
                ) {
                    Text(
                        text = app.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "v${app.versions.maxOfOrNull { it.versionNumber } ?: 1} · ${uiState.selectedModel.name} (toca para renombrar)",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPickModel) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Cambiar modelo", tint = accent)
                }
                IconButton(onClick = onExportHtml) {
                    Icon(Icons.Default.Download, contentDescription = "Exportar archivo HTML", tint = c.secondary)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        TextButton(onClick = onGenerationSettings, enabled = !uiState.isGenerating && !uiState.isResolvingModel) {
            Text("Parámetros · ${uiState.maxTokens} tokens · T ${"%.2f".format(uiState.temperature)}")
        }
        // Tab switcher: Preview | Código | Versiones
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrbitFilterChip(
                selected = uiState.workspaceTab == 0,
                onClick = { onSelectTab(0) },
                label = "Preview en vivo",
                accent = accent
            )
            OrbitFilterChip(
                selected = uiState.workspaceTab == 1,
                onClick = { onSelectTab(1) },
                label = "Código (${app.htmlCode.lines().size} líneas)",
                accent = accent
            )
            OrbitFilterChip(
                selected = uiState.workspaceTab == 2,
                onClick = { onSelectTab(2) },
                label = "Versiones (${app.versions.size})",
                accent = accent
            )
        }

        uiState.statusMessage?.let { msg ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = accent, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClearNotices, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(err, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    if (uiState.canRetryGeneration) TextButton(onClick = onRetry) { Text("Reintentar") }
                    IconButton(onClick = onClearNotices, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar error", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState.workspaceTab) {
                0 -> LiveAppPreviewTab(
                    appId = app.id,
                    htmlCode = app.htmlCode,
                    reloadNonce = uiState.previewReloadNonce,
                    consoleErrors = uiState.consoleErrors,
                    isGenerating = uiState.isGenerating,
                    accent = accent,
                    onReload = onReloadPreview,
                    onConsoleError = onConsoleError,
                    onFixErrorsWithAi = onFixConsoleErrors,
                    onInspectCode = { onSelectTab(1) }
                )
                1 -> CodeInspectorAndEditorTab(
                    htmlCode = app.htmlCode,
                    accent = accent,
                    onSaveManualCode = onSaveManualCode,
                    enabled = !uiState.isGenerating
                )
                else -> AppVersionsTab(
                    versions = app.versions,
                    currentHtml = app.htmlCode,
                    accent = accent,
                    onRestore = onRestoreVersion,
                    enabled = !uiState.isGenerating
                )
            }
        }

        if (uiState.isGenerating) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(aes.chipShape()), color = accent)
            Text(
                text = uiState.generationStage ?: "Actualizando aplicación...",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                modifier = Modifier.padding(top = 3.dp)
            )
            CodeStudioGenerationClock(uiState.generationStartedAt)
            if (uiState.streamingRawOutput.isNotBlank()) Text(uiState.streamingRawOutput.takeLast(400), maxLines = 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = c.textSecondary)
            TextButton(onClick = onStopGeneration, enabled = !uiState.isCommitting) { Text(if (uiState.isCommitting) "Guardando..." else "Detener generación") }
        }

        Spacer(Modifier.height(6.dp))

        // Bottom persistent Google AI Studio prompt iterator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(aes.cardShape())
                .background(c.surfaceElevated.copy(alpha = 0.90f))
                .border(1.dp, accent.copy(alpha = 0.55f), aes.cardShape())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp, max = 110.dp)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (iterateDraft.isEmpty()) {
                    Text(
                        text = "Iterar app: 'Cambia colores', 'Agrega botón', 'Hazlo más compacto'...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary.copy(alpha = 0.75f)
                    )
                }
                BasicTextField(
                    value = iterateDraft,
                    onValueChange = { iterateDraft = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(accent),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("code_workspace_iterate_input")
                )
            }

            val canSend = iterateDraft.isNotBlank() && !uiState.isGenerating && !uiState.isResolvingModel && !uiState.modelUnavailable
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(42.dp)
                    .clip(aes.buttonShape())
                    .background(if (canSend) accent else c.border.copy(alpha = 0.35f))
                    .clickable(enabled = canSend, role = Role.Button) {
                        val toApply = iterateDraft
                        iterateDraft = ""
                        onIterate(toApply)
                    }
                    .testTag("code_workspace_iterate_send"),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = c.onPrimary)
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Aplicar cambio con IA",
                        tint = if (canSend) c.onPrimary else c.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showRenameDialog) {
        var titleDraft by remember(app.title) { mutableStateOf(app.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Renombrar app", color = c.textPrimary) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    label = { Text("Nombre de la app") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameApp(titleDraft)
                        showRenameDialog = false
                    }
                ) {
                    Text("Guardar", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveAppPreviewTab(
    appId: String,
    htmlCode: String,
    reloadNonce: Int,
    consoleErrors: List<String>,
    isGenerating: Boolean,
    accent: Color,
    onReload: () -> Unit,
    onConsoleError: (String) -> Unit,
    onFixErrorsWithAi: () -> Unit,
    onInspectCode: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OrbitFilterChip(selected = false, onClick = onReload, label = "Recargar", accent = accent)
                OrbitFilterChip(selected = false, onClick = onInspectCode, label = "Ver código", accent = c.secondary)
            }
            Text("Sandbox WebView", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        }

        if (consoleErrors.isNotEmpty()) {
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(10.dp)) {
                Text(
                    text = "Error detectado en consola: ${consoleErrors.first()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                OrbitActionButton(
                    text = if (isGenerating) "Corrigiendo..." else "Corregir error con IA",
                    icon = Icons.Default.AutoAwesome,
                    enabled = !isGenerating,
                    accent = MaterialTheme.colorScheme.error,
                    onClick = onFixErrorsWithAi,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(aes.cardShape()),
            shape = aes.cardShape(),
            border = BorderStroke(1.2.dp, c.border),
            color = c.surfaceOpaque
        ) {
            val origin = remember(appId) { "https://app-" + java.security.MessageDigest.getInstance("SHA-256").digest(appId.toByteArray(Charsets.UTF_8)).take(16).joinToString("") { "%02x".format(it.toInt() and 0xff) } + ".orbit.invalid/" }
            androidx.compose.runtime.key(appId) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        settings.loadsImagesAutomatically = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val scheme = request?.url?.scheme.orEmpty()
                                return scheme != "data" && scheme != "about" && scheme != "blob"
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                    onConsoleError("Línea ${consoleMessage.lineNumber()}: ${consoleMessage.message().orEmpty()}")
                                }
                                return super.onConsoleMessage(consoleMessage)
                            }
                        }
                    }
                },
                update = { webView ->
                    val sig = "${htmlCode.hashCode()}_$reloadNonce"
                    if (webView.tag != sig) {
                        webView.tag = sig
                        webView.loadDataWithBaseURL(
                            origin,
                            htmlCode,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
                onRelease = { view -> view.stopLoading(); view.destroy() }
            )
            }
        }
    }
}

@Composable
private fun CodeInspectorAndEditorTab(
    htmlCode: String,
    accent: Color,
    onSaveManualCode: (String) -> Unit,
    enabled: Boolean = true
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val context = LocalContext.current
    var isEditing by remember(htmlCode) { mutableStateOf(false) }
    var draft by remember(htmlCode) { mutableStateOf(TextFieldValue(htmlCode)) }
    var undo by remember(htmlCode) { mutableStateOf(emptyList<TextFieldValue>()) }
    var redo by remember(htmlCode) { mutableStateOf(emptyList<TextFieldValue>()) }
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    val matches = remember(draft.text, query) { codeStudioMatchOffsets(draft.text, query) }
    val style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp, color = c.textPrimary)
    val highlighted = remember(htmlCode, c.primary, c.secondary, c.tertiary, c.textPrimary, c.textSecondary) {
        buildSimpleSyntaxHighlight(htmlCode, c.textPrimary, accent, c.tertiary, c.secondary, c.textSecondary)
    }

    fun change(next: TextFieldValue) {
        if (next.text != draft.text) {
            undo = (undo + draft).takeLast(40)
            redo = emptyList()
        }
        draft = next
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("index.html · HTML / CSS / JS", style = MaterialTheme.typography.labelMedium, color = accent)
            if (draft.text != htmlCode) Text("● Sin guardar", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Ruta", "index.html"))
                Toast.makeText(context, "Ruta copiada", Toast.LENGTH_SHORT).show()
            }) { Text("Copiar ruta") }
            TextButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("ORBIT App HTML", draft.text))
                Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
            }) { Text("Copiar") }
            TextButton(onClick = { showSearch = !showSearch }) { Text("Buscar") }
            if (isEditing) {
                TextButton(onClick = { onSaveManualCode(draft.text); isEditing = false }, enabled = enabled && draft.text.isNotBlank()) { Text("Guardar") }
                TextButton(onClick = { draft = TextFieldValue(htmlCode); undo = emptyList(); redo = emptyList(); isEditing = false }) { Text("Descartar") }
            } else TextButton(onClick = { isEditing = true }, enabled = enabled) { Text("Editar") }
        }
        if (isEditing) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { redo = (redo + draft).takeLast(40); draft = undo.last(); undo = undo.dropLast(1) }, enabled = enabled && undo.isNotEmpty()) { Text("Deshacer") }
            TextButton(onClick = { undo = (undo + draft).takeLast(40); draft = redo.last(); redo = redo.dropLast(1) }, enabled = enabled && redo.isNotEmpty()) { Text("Rehacer") }
            Text("${draft.text.count { it == '\n' } + 1} líneas", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
        }
        if (showSearch) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Buscar texto") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(replacement, { replacement = it }, label = { Text("Reemplazar") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                Text("${matches.size} coincidencias", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = {
                    val offset = matches.firstOrNull { it >= draft.selection.max } ?: matches.first()
                    isEditing = true
                    draft = draft.copy(selection = TextRange(offset, offset + query.length))
                }, enabled = matches.isNotEmpty() && enabled) { Text("Siguiente") }
                TextButton(onClick = {
                    isEditing = true
                    change(TextFieldValue(draft.text.replace(query, replacement)))
                }, enabled = matches.isNotEmpty() && enabled) { Text("Reemplazar todo") }
            }
            if (draft.selection.length > 0 && isEditing) Text("Línea ${draft.text.take(draft.selection.min).count { it == '\n' } + 1}", style = MaterialTheme.typography.labelSmall)
        }

        val displayed = if (isEditing) draft.text else htmlCode
        val numbers = remember(displayed) { (1..(displayed.count { it == '\n' } + 1)).joinToString("\n") }
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(numbers, style = style.copy(color = c.textSecondary), softWrap = false)
                if (isEditing) {
                    BasicTextField(value = draft, onValueChange = { change(it) }, enabled = enabled,
                        textStyle = style, cursorBrush = SolidColor(accent))
                } else Text(highlighted, style = style, softWrap = false)
            }
        }
    }
}

@Composable
private fun AppVersionsTab(
    versions: List<OrbitCodeAppVersion>,
    currentHtml: String,
    accent: Color,
    onRestore: (OrbitCodeAppVersion) -> Unit,
    enabled: Boolean = true
) {
    val c = LocalOrbitAesthetic.current.colors
    val reversed = remember(versions) { versions.reversed() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        items(reversed, key = { "${it.versionNumber}_${it.timestampMillis}" }) { ver ->
            val timeLabel = remember(ver.timestampMillis) {
                SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(ver.timestampMillis))
            }
            val isCurrent = ver.htmlCode == currentHtml
            OrbitPanel(accentColor = if (isCurrent) accent else c.border) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Versión v${ver.versionNumber} · $timeLabel", style = MaterialTheme.typography.labelMedium, color = accent)
                    if (!isCurrent) {
                        TextButton(onClick = { onRestore(ver) }, enabled = enabled) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restaurar")
                        }
                    } else {
                        Text("Activa", style = MaterialTheme.typography.labelSmall, color = c.secondary)
                    }
                }
                if (ver.prompt.isNotBlank()) {
                    Text(ver.prompt, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                if (ver.summary.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(ver.summary, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                if (ver.requestedModelId != null) {
                    Text("Solicitado: ${ver.requestedModelId} · Respondió: ${ver.resolvedModelId ?: "no informado"}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    val tokens = ver.usageTokens?.let { "${if (ver.tokensEstimated) "~" else ""}$it tokens" } ?: "Tokens no informados"
                    val cost = ver.estimatedCostUsd?.let { "USD ~${"%.5f".format(it)}" } ?: "Coste no disponible"
                    val duration = ver.elapsedMillis?.let { "${"%.1f".format(it / 1000.0)} s" }.orEmpty()
                    Text("$tokens · $cost · $duration", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
        }
    }
}

private fun buildSimpleSyntaxHighlight(
    code: String,
    baseColor: Color,
    tagColor: Color,
    stringColor: Color,
    keywordColor: Color,
    commentColor: Color
): AnnotatedString {
    if (code.length > 120_000) return AnnotatedString(code)
    val trimmed = code
    return buildAnnotatedString {
        append(trimmed)
        addStyle(SpanStyle(color = baseColor), 0, trimmed.length)

        Regex("</?[a-zA-Z0-9-]+|/?\\s*>").findAll(trimmed).forEach { m ->
            addStyle(SpanStyle(color = tagColor), m.range.first, m.range.last + 1)
        }
        Regex("\"[^\"\\n]{0,180}\"|'[^'\\n]{0,180}'").findAll(trimmed).forEach { m ->
            addStyle(SpanStyle(color = stringColor), m.range.first, m.range.last + 1)
        }
        Regex("\\b(const|let|var|function|return|if|else|for|while|class|async|await|document|window|addEventListener)\\b").findAll(trimmed).forEach { m ->
            addStyle(SpanStyle(color = keywordColor), m.range.first, m.range.last + 1)
        }
        Regex("//[^\\n]*|<!--([\\s\\S]*?)-->").findAll(trimmed).forEach { m ->
            addStyle(SpanStyle(color = commentColor), m.range.first, m.range.last + 1)
        }
    }
}

@Composable
private fun CodeStudioGenerationSettingsDialog(
    state: CodeStudioUiState,
    onApply: (Double, Int, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var temp by remember { mutableStateOf(state.temperature.toString()) }
    var max by remember { mutableStateOf(state.maxTokens.toString()) }
    var inherit by remember { mutableStateOf(state.inheritActiveAesthetic) }
    val temperature = temp.replace(',', '.').toDoubleOrNull()
    val tokens = max.toIntOrNull()
    val valid = temperature != null && temperature in 0.0..1.5 && tokens != null && tokens in 256..65536
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Parámetros de Code Studio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (state.selectedAppId == null) "Preferencias para proyectos nuevos" else "Preferencias de este proyecto")
                OutlinedTextField(temp, { temp = it }, label = { Text("Temperatura (0–1,5)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(max, { max = it }, label = { Text("Tokens de salida (256–65536)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("El proveedor puede imponer límites inferiores. El máximo solicitado no garantiza esa longitud.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Heredar estética activa", modifier = Modifier.weight(1f))
                    Switch(inherit, { inherit = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (valid) onApply(temperature!!, tokens!!, inherit) }, enabled = valid) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun CodeStudioGenerationClock(started: Long) {
    val start = remember(started) { started.takeIf { it > 0L } ?: android.os.SystemClock.elapsedRealtime() }
    var elapsed by remember { mutableStateOf(0L) }
    LaunchedEffect(start) {
        while (true) {
            elapsed = (android.os.SystemClock.elapsedRealtime() - start).coerceAtLeast(0L) / 1000
            kotlinx.coroutines.delay(1000)
        }
    }
    Text("Tiempo: " + String.format(java.util.Locale.US, "%02d:%02d", elapsed / 60, elapsed % 60), style = MaterialTheme.typography.labelSmall)
}
