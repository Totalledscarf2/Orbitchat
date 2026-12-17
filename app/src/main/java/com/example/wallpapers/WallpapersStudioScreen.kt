package com.example.wallpapers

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.AestheticCatalog
import com.example.atelier.AestheticPackage
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitPanel
import com.example.atelier.cardShape
import com.example.atelier.chipShape
import com.example.atelier.parseHexColor
import com.example.customization.OrbitColorPickerDialog

@Composable
fun WallpapersStudioScreen(
    viewModel: OrbitWallpapersViewModel,
    availableCustomAesthetics: List<AestheticPackage>,
    onApplyWallpaperToOrbit: (String, String) -> Unit,
    onSwitchToPostersStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.atelier
    val context = LocalContext.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedLibrary by viewModel.savedLibrary.collectAsStateWithLifecycle()
    val design = uiState.currentDesign

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Estudio IA, 1=Capas & Edición, 2=Biblioteca
    var showSvgDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OrbitDepartmentHeader(
            title = "ORBIT Wallpapers",
            subtitle = "Motor generativo Text-to-Design · Composición vectorial editable",
            accent = accent,
            badge = "${uiState.selectedAesthetic.name.uppercase()} · ${design.aspectPreset.exportWidth}×${design.aspectPreset.exportHeight}",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onSwitchToPostersStudio != null) {
                        IconButton(
                            onClick = onSwitchToPostersStudio,
                            modifier = Modifier.testTag("wallpapers_switch_posters")
                        ) {
                            Icon(
                                Icons.Default.Brush,
                                contentDescription = "Ir a Posters Studio",
                                tint = c.secondary
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.undoOrRestoreVersion() },
                        enabled = uiState.versionHistory.isNotEmpty()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Deshacer",
                            tint = if (uiState.versionHistory.isNotEmpty()) accent else c.textSecondary.copy(alpha = 0.4f)
                        )
                    }
                    IconButton(onClick = { showHistoryDialog = true }) {
                        Icon(Icons.Default.History, contentDescription = "Versiones", tint = accent)
                    }
                    IconButton(onClick = { showSvgDialog = true }) {
                        Icon(Icons.Default.Code, contentDescription = "Ver SVG / JSON", tint = c.primary)
                    }
                }
            }
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "Estudio IA",
                1 to "Capas y Edición (${design.elements.size})",
                2 to "Biblioteca (${savedLibrary.size})"
            ).forEach { (idx, label) ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = aes.chipShape(),
                    modifier = Modifier.testTag("wallpapers_tab_$idx")
                )
            }
        }

        if (uiState.isGenerating || uiState.isExporting) {
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
        }

        uiState.statusMessage?.let { msg ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = accent, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (activeTab != 2) {
                item {
                    WallpaperPreviewStage(
                        design = design,
                        selectedElementId = uiState.selectedElementId,
                        onSelectElement = { id ->
                            viewModel.selectElement(id)
                            if (id != null && activeTab == 0) activeTab = 1
                        },
                        onSave = { showSaveDialog = true },
                        onApply = {
                            viewModel.applyCurrentAsOrbitBackground(context) { uri, title ->
                                onApplyWallpaperToOrbit(uri.toString(), title)
                            }
                        },
                        onExport = { showExportDialog = true },
                        accent = accent
                    )
                }
            }

            when (activeTab) {
                0 -> item {
                    AiCreationStudioPanel(
                        uiState = uiState,
                        allAesthetics = AestheticCatalog.builtInPackages + availableCustomAesthetics,
                        viewModel = viewModel,
                        accent = accent
                    )
                }
                1 -> item {
                    WallpaperElementEditorPanel(
                        design = design,
                        selectedElementId = uiState.selectedElementId,
                        viewModel = viewModel,
                        accent = accent
                    )
                }
                2 -> {
                    if (savedLibrary.isEmpty()) {
                        item {
                            OrbitPanel {
                                Text("Tu biblioteca de fondos está vacía.", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text("Crea o edita una composición en Estudio IA y pulsa Guardar para conservar versiones e iteraciones.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                            }
                        }
                    }
                    items(savedLibrary, key = { it.id }) { item ->
                        SavedWallpaperCard(
                            item = item,
                            onLoad = {
                                viewModel.loadSavedItem(item)
                                activeTab = 1
                            },
                            onApply = {
                                viewModel.loadSavedItem(item)
                                viewModel.applyCurrentAsOrbitBackground(context) { uri, title ->
                                    onApplyWallpaperToOrbit(uri.toString(), title)
                                }
                            },
                            onDelete = { viewModel.deleteSavedItem(item.id) },
                            accent = accent
                        )
                    }
                }
            }
        }
    }

    if (showSvgDialog) {
        SvgCodeInspectorDialog(design = design, onDismiss = { showSvgDialog = false })
    }
    if (showHistoryDialog) {
        VersionHistoryDialog(
            versions = uiState.versionHistory,
            onRestore = { viewModel.undoOrRestoreVersion(it) },
            onDismiss = { showHistoryDialog = false }
        )
    }
    if (showSaveDialog) {
        var titleInput by remember { mutableStateOf(design.title) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Guardar en Biblioteca", color = c.textPrimary) },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(64) },
                    label = { Text("Nombre del diseño") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveCurrentToLibrary(titleInput)
                    showSaveDialog = false
                }) { Text("Guardar", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancelar", color = c.textSecondary) }
            }
        )
    }
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Exportar composición (${design.aspectPreset.exportWidth}×${design.aspectPreset.exportHeight})", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitActionButton(
                        text = "Guardar PNG en Galería",
                        icon = Icons.Default.Download,
                        onClick = {
                            viewModel.exportToGallery(context, asJpeg = false)
                            showExportDialog = false
                        },
                        accent = accent,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OrbitActionButton(
                        text = "Guardar JPEG en Galería",
                        icon = Icons.Default.Download,
                        onClick = {
                            viewModel.exportToGallery(context, asJpeg = true)
                            showExportDialog = false
                        },
                        accent = c.secondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OrbitActionButton(
                        text = "Compartir archivo PNG",
                        icon = Icons.Default.Share,
                        onClick = {
                            viewModel.shareExportFile(context, asSvg = false)
                            showExportDialog = false
                        },
                        accent = c.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OrbitActionButton(
                        text = "Compartir vector SVG",
                        icon = Icons.Default.Code,
                        onClick = {
                            viewModel.shareExportFile(context, asSvg = true)
                            showExportDialog = false
                        },
                        accent = c.tertiary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cerrar", color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun WallpaperPreviewStage(
    design: WallpaperDesignSchema,
    selectedElementId: String?,
    onSelectElement: (String?) -> Unit,
    onSave: () -> Unit,
    onApply: () -> Unit,
    onExport: () -> Unit,
    accent: Color
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val ratio = design.aspectPreset.previewRatio.coerceIn(0.48f, 1.9f)
    val previewHeightCap = if (ratio < 0.9f) 240.dp else 320.dp

    OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .widthIn(max = previewHeightCap)
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(aes.cardShape())
                    .border(1.5.dp, accent.copy(alpha = 0.65f), aes.cardShape())
            ) {
                WallpaperLiveCanvas(
                    design = design,
                    selectedElementId = selectedElementId,
                    onSelectElement = onSelectElement,
                    modifier = Modifier.fillMaxSize().testTag("wallpaper_live_canvas")
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(design.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            if (design.designNotes.isNotBlank()) {
                Text(
                    text = design.designNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text("Toca cualquier elemento del lienzo para editarlo", style = MaterialTheme.typography.labelSmall, color = accent)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrbitActionButton(
                    text = "Guardar",
                    icon = Icons.Default.BookmarkAdd,
                    onClick = onSave,
                    accent = c.secondary,
                    modifier = Modifier.weight(1f)
                )
                OrbitActionButton(
                    text = "Exportar",
                    icon = Icons.Default.Download,
                    onClick = onExport,
                    accent = c.primary,
                    modifier = Modifier.weight(1f)
                )
                OrbitActionButton(
                    text = "Aplicar",
                    icon = Icons.Default.Wallpaper,
                    onClick = onApply,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AiCreationStudioPanel(
    uiState: WallpapersStudioUiState,
    allAesthetics: List<AestheticPackage>,
    viewModel: OrbitWallpapersViewModel,
    accent: Color
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var promptInput by rememberSaveable { mutableStateOf("") }
    var modifyInput by rememberSaveable { mutableStateOf("") }
    var editingPaletteIndex by remember { mutableStateOf<Int?>(null) }

    val styleProfile = remember(uiState.selectedAesthetic) {
        AtelierStyleRegistry.profileFor(uiState.selectedAesthetic)
    }
    val activeSwatches = uiState.customPalette.ifEmpty { styleProfile.paletteHexes.take(4) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        com.example.core.ui.OrbitModelPicker(uiState.openRouterModelId, viewModel::selectAiModel, viewModel::loadPosterModels, textOnly = true, enabled = !uiState.isGenerating)
        // 1. Atelier Aesthetic Profile Selector
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
            Text("1. Estética de Atelier y Lenguaje Visual", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allAesthetics.distinctBy { it.id }.forEach { pkg ->
                    FilterChip(
                        selected = uiState.selectedAesthetic.id == pkg.id,
                        onClick = { viewModel.selectAesthetic(pkg, loadStarterIfEmptyOrRequested = true) },
                        label = { Text(pkg.name, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Materiales: ${styleProfile.materialFinish}\nReglas: ${styleProfile.compositionRules}",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("PALETA ACTIVA (TOCA PARA EDITAR)", style = MaterialTheme.typography.labelSmall, color = accent)
                if (uiState.customPalette.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearCustomPalette() }) {
                        Text("Restaurar", color = c.secondary)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                activeSwatches.forEachIndexed { idx, hex ->
                    val col = parseHexColor(hex, accent)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(1.5.dp, c.border, CircleShape)
                            .clickable { editingPaletteIndex = idx }
                    )
                }
            }
        }

        // 2. Text-to-Design Prompt & Presets
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
            Text("2. Crear fondo desde descripción (IA Text-to-Design)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Describe formas, sensaciones, patrones o elementos. La IA diseña la estructura vectorial y nuestro motor la dibuja en píxeles.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary
            )
            Spacer(Modifier.height(8.dp))

            Text("RESOLUCIÓN Y PROPORCIÓN", style = MaterialTheme.typography.labelSmall, color = accent)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WallpaperAspectPreset.entries.forEach { ap ->
                    FilterChip(
                        selected = uiState.currentDesign.aspectPreset == ap,
                        onClick = { viewModel.setAspectPreset(ap) },
                        label = { Text(ap.label, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text("ENFOQUE COMPOSITIVO", style = MaterialTheme.typography.labelSmall, color = accent)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompositionStylePreset.entries.forEach { cs ->
                    FilterChip(
                        selected = uiState.compositionStyle == cs,
                        onClick = { viewModel.setCompositionStyle(cs) },
                        label = { Text(cs.label, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                placeholder = { Text("Ej: Arcos acrílicos diagonales con orbes de vidrio, destellos estrella lima y degradado oceánico") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("wallpapers_prompt_input")
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OrbitActionButton(
                    text = if (uiState.isGenerating) "Diseñando..." else "Diseñar fondo",
                    icon = Icons.Default.AutoAwesome,
                    enabled = !uiState.isGenerating,
                    onClick = { viewModel.generateWithAi(promptInput) },
                    accent = accent,
                    modifier = Modifier.weight(1.3f).testTag("wallpapers_generate_btn")
                )
                OrbitActionButton(
                    text = "Variación",
                    icon = Icons.Default.Shuffle,
                    enabled = !uiState.isGenerating,
                    onClick = { viewModel.generateVariationWithAi() },
                    accent = c.secondary,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        // 3. Conversational Modification of Current Design
        OrbitPanel(accentColor = c.primary, contentPadding = PaddingValues(14.dp)) {
            Text("3. Modificar este diseño por conversación", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Pide ajustes precisos sobre la composición actual sin empezar desde cero.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = modifyInput,
                onValueChange = { modifyInput = it },
                placeholder = { Text("Ej: Haz que tenga más elementos, elimina los círculos y usa tonos verdes y naranjas") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("wallpapers_modify_input")
            )
            Spacer(Modifier.height(8.dp))
            OrbitActionButton(
                text = if (uiState.isGenerating) "Aplicando cambios..." else "Modificar diseño actual con IA",
                icon = Icons.Default.AutoAwesome,
                enabled = modifyInput.isNotBlank() && !uiState.isGenerating,
                onClick = {
                    val txt = modifyInput
                    modifyInput = ""
                    viewModel.modifyCurrentWithAi(txt)
                },
                accent = c.primary,
                modifier = Modifier.fillMaxWidth().testTag("wallpapers_modify_btn")
            )
        }
    }

    editingPaletteIndex?.let { idx ->
        OrbitColorPickerDialog(
            title = "Color de paleta #${idx + 1}",
            initialHex = activeSwatches.getOrElse(idx) { "#5CC8FF" },
            onSelectHex = { hex -> viewModel.setCustomPaletteColor(idx, hex) },
            onDismiss = { editingPaletteIndex = null }
        )
    }
}

@Composable
private fun SavedWallpaperCard(
    item: SavedWallpaperItem,
    onLoad: () -> Unit,
    onApply: () -> Unit,
    onDelete: () -> Unit,
    accent: Color
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 96.dp)
                    .clip(aes.chipShape())
                    .border(1.dp, c.border, aes.chipShape())
            ) {
                WallpaperLiveCanvas(design = item.design, modifier = Modifier.fillMaxSize())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(item.design.aestheticName.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent)
                Text(item.design.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${item.design.elements.size} capas · ${item.design.aspectPreset.label} · ${item.versionHistory.size + 1} vers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitActionButton(text = "Editar", onClick = onLoad, accent = c.secondary, modifier = Modifier.weight(1f))
                    OrbitActionButton(text = "Aplicar", onClick = onApply, accent = accent, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
