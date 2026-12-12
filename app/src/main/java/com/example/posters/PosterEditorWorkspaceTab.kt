package com.example.posters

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.atelier.AestheticPackage
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitFontChoice
import com.example.atelier.OrbitPanel
import com.example.atelier.parseHexColor
import com.example.customization.OrbitColorPickerDialog

@Composable
fun PosterEditorWorkspaceTab(
    uiState: PostersStudioUiState,
    collections: List<PosterCollection>,
    allAesthetics: List<AestheticPackage>,
    accent: Color,
    onSelectLayer: (String?) -> Unit,
    onDragLayer: (String, Float, Float) -> Unit,
    onUpdateLayer: (String, (PosterOverlayLayer) -> PosterOverlayLayer) -> Unit,
    onAddLayer: (PosterOverlayRole, String) -> Unit,
    onRemoveLayer: (String) -> Unit,
    onReorderLayer: (String, Boolean) -> Unit,
    onUpdateFilter: ((PosterBackgroundFilter) -> PosterBackgroundFilter) -> Unit,
    onSwitchTextStrategy: (PosterTextStrategy) -> Unit,
    onUpdateFormat: (PosterAspectPreset, Int, Int) -> Unit,
    onCommitSnapshot: (String) -> Unit,
    onApplyNaturalEdit: (String) -> Unit,
    onGenerateVariation: (String?, String?, Boolean) -> Unit,
    onRestoreRevision: (PosterRevision) -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onAssignCollection: (String) -> Unit,
    onExportToGallery: (PosterExportFormat, PosterExportResolution, Int) -> Unit,
    onSharePoster: (PosterExportFormat, PosterExportResolution, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    val project = uiState.editingProject ?: return
    val revision = uiState.workingRevision ?: project.activeRevision ?: return

    var activeToolTab by rememberSaveable { mutableIntStateOf(0) }
    var naturalEditInput by rememberSaveable { mutableStateOf("") }
    var showArtDirectionSheet by remember { mutableStateOf(false) }
    var showCollectionPicker by remember { mutableStateOf(false) }
    var layerColorPickerTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // (layerId, isPill)
    var showBgTintPicker by remember { mutableStateOf(false) }

    var exportFormat by rememberSaveable { mutableStateOf(PosterExportFormat.PNG) }
    var exportRes by rememberSaveable { mutableStateOf(PosterExportResolution.HIGH_2K) }
    var jpgQuality by rememberSaveable { mutableIntStateOf(94) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 26.dp)
    ) {
        // 1. Project Header Actions & Interactive WYSIWYG Canvas
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(project.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text(
                            "${revision.brief.creativeMode.label} · ${revision.brief.textStrategy.label} · v${revision.versionNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    IconButton(onClick = { showArtDirectionSheet = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Ver Dirección de Arte", tint = accent)
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (project.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorito",
                            tint = if (project.favorite) c.secondary else c.textSecondary
                        )
                    }
                    IconButton(onClick = { showCollectionPicker = true }) {
                        Icon(Icons.Default.Bookmark, contentDescription = "Colección", tint = c.textSecondary)
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicar", tint = c.textSecondary)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PosterLiveCanvas(
                        revision = revision,
                        bitmap = uiState.activeBitmap,
                        selectedLayerId = uiState.selectedLayerId,
                        interactive = revision.brief.textStrategy == PosterTextStrategy.HYBRID_OVERLAY,
                        onSelectLayer = { onSelectLayer(it) },
                        onDragLayer = onDragLayer,
                        modifier = Modifier.widthIn(max = 360.dp)
                    )
                }

                if (revision.brief.textStrategy == PosterTextStrategy.HYBRID_OVERLAY) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Toca o arrastra cualquier bloque de texto sobre el lienzo para ajustar la jerarquía.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary
                    )
                }
            }
        }

        // 2. Editing Tools Selector
        item {
            val tools = listOf(
                0 to "Edición IA",
                1 to "Paleta & Densidad",
                2 to "Tipografía & Capas",
                3 to "Formato & Exportar",
                4 to "Revisiones (${project.revisions.size})"
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tools.forEach { (idx, label) ->
                    OrbitFilterChip(
                        selected = activeToolTab == idx,
                        onClick = { activeToolTab = idx },
                        label = label,
                        accent = accent
                    )
                }
            }
        }

        // 3. Active Tool Body
        when (activeToolTab) {
            0 -> item {
                OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                    Text("Modificar sin empezar de cero (IA)", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    OrbitAdaptiveTextField(
                        value = naturalEditInput,
                        onValueChange = { naturalEditInput = it },
                        label = "Solicitar modificación en lenguaje natural",
                        placeholder = "Ej. Haz el fondo más nocturno, cambia el titular a estilo brutalista y añade grano analógico...",
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("poster_natural_edit_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OrbitActionButton(
                        text = "Aplicar Cambio con IA",
                        onClick = {
                            val req = naturalEditInput
                            if (req.isNotBlank()) {
                                onApplyNaturalEdit(req)
                                naturalEditInput = ""
                            }
                        },
                        enabled = !uiState.isLoading && naturalEditInput.isNotBlank(),
                        icon = Icons.Default.AutoAwesome,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth().testTag("poster_natural_edit_btn")
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("Acciones Rápidas de Composición y Fondo", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OrbitFilterChip(
                            selected = false,
                            onClick = { onGenerateVariation(null, "Explora una composición alternativa y encuadre fresco manteniendo el mismo ADN.", false) },
                            label = "Nueva variación",
                            accent = accent
                        )
                        OrbitFilterChip(
                            selected = false,
                            onClick = { onGenerateVariation("Reimagina el fondo con mayor profundidad atmosférica manteniendo el foco central limpio", null, true) },
                            label = "Modificar fondo",
                            accent = c.secondary
                        )
                        OrbitFilterChip(
                            selected = false,
                            onClick = { onGenerateVariation("Simplifica los elementos secundarios para dejar mayor espacio negativo minimalista", null, true) },
                            label = "Menos densidad IA",
                            accent = accent
                        )
                        OrbitFilterChip(
                            selected = false,
                            onClick = { onGenerateVariation("Enriquece el cartel con ornamentos gráficos, texturas y elementos dinámicos acordes al ADN", null, true) },
                            label = "Más densidad IA",
                            accent = accent
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Estrategia Tipográfica del Lienzo", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterTextStrategy.entries.forEach { st ->
                            OrbitFilterChip(
                                selected = revision.brief.textStrategy == st,
                                onClick = { onSwitchTextStrategy(st) },
                                label = st.label,
                                accent = accent
                            )
                        }
                    }
                }
            }

            1 -> item {
                val f = revision.backgroundFilter
                OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                    Text("Paleta, Atmósfera y Densidad Gráfica", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(8.dp))

                    FilterSliderRow("Densidad de marco / overlays", f.overlayDensity, 0f..1f) { v ->
                        onUpdateFilter { it.copy(overlayDensity = v) }
                    }
                    FilterSliderRow("Contraste", f.contrast, 0.7f..1.45f) { v ->
                        onUpdateFilter { it.copy(contrast = v) }
                    }
                    FilterSliderRow("Saturación cromática", f.saturation, 0f..1.6f) { v ->
                        onUpdateFilter { it.copy(saturation = v) }
                    }
                    FilterSliderRow("Luminosidad", f.brightness, -0.3f..0.3f) { v ->
                        onUpdateFilter { it.copy(brightness = v) }
                    }
                    FilterSliderRow("Viñeta dramática", f.vignetteStrength, 0f..0.75f) { v ->
                        onUpdateFilter { it.copy(vignetteStrength = v) }
                    }
                    FilterSliderRow("Grano analógico", f.grainStrength, 0f..0.45f) { v ->
                        onUpdateFilter { it.copy(grainStrength = v) }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(f.tintHex.ifBlank { "#0084E8" }, accent))
                                    .border(1.dp, c.border, CircleShape)
                                    .clickable { showBgTintPicker = true }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Tinte de paleta", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                        }
                        if (f.tintStrength > 0.01f) {
                            TextButton(onClick = { onUpdateFilter { it.copy(tintStrength = 0f) } }) {
                                Text("Quitar tinte")
                            }
                        }
                    }
                    FilterSliderRow("Intensidad del tinte", f.tintStrength, 0f..0.6f) { v ->
                        onUpdateFilter { it.copy(tintStrength = v, tintHex = it.tintHex.ifBlank { "#0084E8" }) }
                    }

                    Spacer(Modifier.height(8.dp))
                    OrbitActionButton(
                        text = "Guardar Ajuste como Nueva Revisión",
                        onClick = { onCommitSnapshot("Ajuste de color y densidad") },
                        icon = Icons.Default.Save,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            2 -> item {
                OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tipografía y Capas Editables", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Row {
                            TextButton(onClick = { onAddLayer(PosterOverlayRole.BADGE, "NUEVA ETIQUETA") }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Sello")
                            }
                            TextButton(onClick = { onAddLayer(PosterOverlayRole.SECONDARY, "Texto adicional") }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Texto")
                            }
                        }
                    }

                    if (revision.brief.textStrategy != PosterTextStrategy.HYBRID_OVERLAY) {
                        Text(
                            "Nota: Estás viendo el póster en modo '${revision.brief.textStrategy.label}'. Activa 'Híbrido (Arte IA + Texto Nítido)' para renderizar y editar estas capas independientes sobre el arte.",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                        Spacer(Modifier.height(6.dp))
                        OrbitActionButton(
                            text = "Activar Capas Híbridas Editables",
                            onClick = { onSwitchTextStrategy(PosterTextStrategy.HYBRID_OVERLAY) },
                            accent = accent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        revision.overlayLayers.forEach { layer ->
                            OrbitFilterChip(
                                selected = layer.id == uiState.selectedLayerId,
                                onClick = { onSelectLayer(layer.id) },
                                label = layer.role.label,
                                accent = accent
                            )
                        }
                    }

                    val selectedLayer = revision.overlayLayers.firstOrNull { it.id == uiState.selectedLayerId }
                        ?: revision.overlayLayers.firstOrNull()

                    if (selectedLayer != null) {
                        Spacer(Modifier.height(10.dp))
                        OrbitAdaptiveTextField(
                            value = selectedLayer.text,
                            onValueChange = { txt -> onUpdateLayer(selectedLayer.id) { it.copy(text = txt) } },
                            label = "Contenido (${selectedLayer.role.label})",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Tipografía", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OrbitFontChoice.entries.forEach { font ->
                                OrbitFilterChip(
                                    selected = selectedLayer.fontChoice == font,
                                    onClick = { onUpdateLayer(selectedLayer.id) { it.copy(fontChoice = font) } },
                                    label = font.label,
                                    accent = accent
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        FilterSliderRow("Tamaño tipográfico", selectedLayer.fontSizeSpBase, 10f..78f) { sz ->
                            onUpdateLayer(selectedLayer.id) { it.copy(fontSizeSpBase = sz) }
                        }
                        FilterSliderRow("Ancho del bloque", selectedLayer.widthFraction, 0.25f..0.94f) { w ->
                            onUpdateLayer(selectedLayer.id) { it.copy(widthFraction = w) }
                        }
                        FilterSliderRow("Rotación", selectedLayer.rotationDeg, -25f..25f) { rot ->
                            onUpdateLayer(selectedLayer.id) { it.copy(rotationDeg = rot) }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PosterTextAlignment.entries.forEach { al ->
                                OrbitFilterChip(
                                    selected = selectedLayer.alignment == al,
                                    onClick = { onUpdateLayer(selectedLayer.id) { it.copy(alignment = al) } },
                                    label = al.label,
                                    accent = c.secondary
                                )
                            }
                            OrbitFilterChip(
                                selected = selectedLayer.uppercase,
                                onClick = { onUpdateLayer(selectedLayer.id) { it.copy(uppercase = !it.uppercase) } },
                                label = "MAYÚS",
                                accent = accent
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { layerColorPickerTarget = selectedLayer.id to false }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(selectedLayer.colorHex, Color.White))
                                        .border(1.dp, c.border, CircleShape)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Color texto", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { layerColorPickerTarget = selectedLayer.id to true }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selectedLayer.pillBackgroundHex.isNotBlank())
                                                parseHexColor(selectedLayer.pillBackgroundHex, accent)
                                            else Color.Transparent
                                        )
                                        .border(1.dp, c.border, CircleShape)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Fondo sello", style = MaterialTheme.typography.labelMedium)
                            }
                            Row {
                                IconButton(onClick = { onReorderLayer(selectedLayer.id, true) }) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Subir jerarquía")
                                }
                                IconButton(onClick = { onReorderLayer(selectedLayer.id, false) }) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar jerarquía")
                                }
                                IconButton(onClick = { onRemoveLayer(selectedLayer.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar capa", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OrbitActionButton(
                            text = "Guardar Cambios Tipográficos en Revisión",
                            onClick = { onCommitSnapshot("Ajuste de tipografía y jerarquía") },
                            icon = Icons.Default.Save,
                            accent = accent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            3 -> item {
                OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                    Text("Proporciones y Exportación", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterAspectPreset.entries.forEach { fmt ->
                            OrbitFilterChip(
                                selected = revision.brief.format == fmt,
                                onClick = {
                                    onUpdateFormat(fmt, revision.brief.customWidthRatio, revision.brief.customHeightRatio)
                                },
                                label = fmt.label,
                                accent = accent
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Formato de Salida", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterExportFormat.entries.forEach { fmt ->
                            OrbitFilterChip(
                                selected = exportFormat == fmt,
                                onClick = { if (fmt.availableNow) exportFormat = fmt },
                                label = fmt.label,
                                accent = if (fmt.availableNow) accent else c.textSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Resolución", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterExportResolution.entries.forEach { res ->
                            val (w, h) = revision.brief.format.resolveExportDimensions(
                                revision.brief.customWidthRatio,
                                revision.brief.customHeightRatio,
                                res.scaleMultiplier
                            )
                            OrbitFilterChip(
                                selected = exportRes == res,
                                onClick = { exportRes = res },
                                label = "${res.label} (${w}×${h})",
                                accent = c.secondary
                            )
                        }
                    }

                    if (exportFormat == PosterExportFormat.JPG) {
                        Spacer(Modifier.height(8.dp))
                        FilterSliderRow("Calidad JPG ($jpgQuality%)", jpgQuality.toFloat(), 65f..100f) { v ->
                            jpgQuality = v.toInt().coerceIn(65, 100)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OrbitActionButton(
                            text = "Guardar en Galería",
                            onClick = { onExportToGallery(exportFormat, exportRes, jpgQuality) },
                            enabled = !uiState.isLoading,
                            icon = Icons.Default.Download,
                            accent = accent,
                            modifier = Modifier.weight(1f).testTag("poster_export_gallery_btn")
                        )
                        OrbitActionButton(
                            text = "Compartir",
                            onClick = { onSharePoster(exportFormat, exportRes, jpgQuality) },
                            enabled = !uiState.isLoading,
                            icon = Icons.Default.Share,
                            accent = c.secondary,
                            modifier = Modifier.weight(1f).testTag("poster_share_btn")
                        )
                    }
                }
            }

            4 -> item {
                OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Historial de Revisiones del Proyecto", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        project.revisions.sortedByDescending { it.versionNumber }.forEach { rev ->
                            val isCurrent = rev.id == project.activeRevisionId
                            OrbitPanel(
                                accentColor = if (isCurrent) accent else c.border,
                                contentPadding = PaddingValues(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onRestoreRevision(rev) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Versión v${rev.versionNumber} ${if (isCurrent) "(Activa)" else ""}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isCurrent) accent else c.textPrimary
                                        )
                                        Text(
                                            rev.changeNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary
                                        )
                                    }
                                    if (!isCurrent) {
                                        TextButton(onClick = { onRestoreRevision(rev) }) {
                                            Text("Restaurar")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showArtDirectionSheet) {
        val ad = revision.artDirection
        AlertDialog(
            onDismissRequest = { showArtDirectionSheet = false },
            title = { Text("Dirección de Arte IA") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Concepto: ${ad.conceptSummary}", style = MaterialTheme.typography.bodySmall)
                    Text("Composición: ${ad.compositionPlan}", style = MaterialTheme.typography.bodySmall)
                    Text("Jerarquía: ${ad.visualHierarchyNotes}", style = MaterialTheme.typography.bodySmall)
                    Text("Tipografía: ${ad.typographyDirection}", style = MaterialTheme.typography.bodySmall)
                    Text("Color: ${ad.colorStrategy}", style = MaterialTheme.typography.bodySmall)
                    Text("Legibilidad: ${ad.legibilityNotes}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showArtDirectionSheet = false }) { Text("Cerrar") }
            }
        )
    }

    if (showCollectionPicker) {
        AlertDialog(
            onDismissRequest = { showCollectionPicker = false },
            title = { Text("Asignar a Colección") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onAssignCollection(""); showCollectionPicker = false }) {
                        Text("Sin colección")
                    }
                    collections.forEach { col ->
                        TextButton(onClick = { onAssignCollection(col.id); showCollectionPicker = false }) {
                            Text(col.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCollectionPicker = false }) { Text("Cerrar") }
            }
        )
    }

    layerColorPickerTarget?.let { (layerId, isPill) ->
        val layer = revision.overlayLayers.firstOrNull { it.id == layerId }
        OrbitColorPickerDialog(
            title = if (isPill) "Color de Fondo del Sello" else "Color de Tipografía",
            initialHex = if (isPill) (layer?.pillBackgroundHex?.ifBlank { "#0084E8" } ?: "#0084E8") else (layer?.colorHex ?: "#FFFFFF"),
            onSelectHex = { hex ->
                onUpdateLayer(layerId) { l ->
                    if (isPill) l.copy(pillBackgroundHex = hex) else l.copy(colorHex = hex)
                }
                layerColorPickerTarget = null
            },
            onDismiss = { layerColorPickerTarget = null }
        )
    }

    if (showBgTintPicker) {
        OrbitColorPickerDialog(
            title = "Color de Tinte Atmosférico",
            initialHex = revision.backgroundFilter.tintHex.ifBlank { "#0084E8" },
            onSelectHex = { hex ->
                onUpdateFilter { it.copy(tintHex = hex, tintStrength = it.tintStrength.coerceAtLeast(0.18f)) }
                showBgTintPicker = false
            },
            onDismiss = { showBgTintPicker = false }
        )
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
