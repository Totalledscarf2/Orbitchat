package com.example.atelier

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.network.SecretsConfig
import com.example.customization.OrbitColorPickerDialog
import kotlin.math.roundToInt

enum class StudioModality(val label: String) {
    AUTOMATIC("Automática"),
    MANUAL("Manual (10D)"),
    HYBRID("Híbrida IA+Manual")
}

private enum class StudioDimension(val label: String) {
    COLORS("Colores"),
    TYPOGRAPHY("Tipografía"),
    GEOMETRY("Geometría"),
    MATERIALS("Materiales"),
    LIGHTING("Iluminación"),
    ICONOGRAPHY("Iconografía"),
    BACKGROUNDS("Fondos"),
    ANIMATIONS("Animaciones"),
    DISTRIBUTION("Distribución"),
    PILLARS("Pilares")
}

@Composable
fun AtelierTransformationStudio(
    uiState: AtelierUiState,
    selectedModality: StudioModality,
    onSelectModality: (StudioModality) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: (Int) -> Unit,
    onSynthesize: (String, AestheticPackage?, AestheticPackage?, Boolean, Boolean, Boolean) -> Unit,
    onUpdateEditing: ((AestheticPackage) -> AestheticPackage) -> Unit,
    onUndo: () -> Unit,
    onApplyCoherence: () -> Unit,
    onRefineConversation: (String) -> Unit,
    onToggleGlobalPreview: () -> Unit,
    onJumpToHomePreview: () -> Unit,
    onGenerateWallpaper: (AestheticPackage) -> Unit,
    onCreatePoster: (AestheticPackage) -> Unit = {},
    onSaveDraft: (AestheticPackage) -> Unit,
    onSaveAndInstall: (AestheticPackage) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    onChooseGenerationModel: () -> Unit = {},
    creationOnly: Boolean = true,
    basePackages: List<AestheticPackage> = AestheticCatalog.builtInPackages,
    onLoadEditing: (AestheticPackage) -> Unit = {}
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val uriHandler = LocalUriHandler.current
    val integrationStatus by SecretsConfig.statusFlow.collectAsStateWithLifecycle()
    var activeDimension by rememberSaveable { mutableIntStateOf(0) }
    var colorPickerTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var prompt by rememberSaveable { mutableStateOf("") }
    var refineInput by rememberSaveable { mutableStateOf("") }
    var baseA by remember { mutableStateOf<AestheticPackage?>(null) }
    var baseB by remember { mutableStateOf<AestheticPackage?>(null) }
    var genArt by rememberSaveable { mutableStateOf(false) }
    var autoCoherence by rememberSaveable { mutableStateOf(true) }
    var useWebTavily by rememberSaveable(integrationStatus.tavilyConfigured) {
        mutableStateOf(integrationStatus.tavilyConfigured)
    }

    val editing = uiState.editingPackage
    val hasCreationResult = uiState.lastOriginalCreationId == editing.id
    val showOutput = if (creationOnly) hasCreationResult else uiState.isLabEditing

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (!creationOnly) item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                Text("ELIGE UNA ESTÉTICA PARA EDITAR", style = MaterialTheme.typography.labelSmall, color = accent)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    basePackages.forEach { pkg ->
                        OrbitFilterChip(
                            selected = uiState.isLabEditing && editing.id == pkg.id,
                            onClick = { if (!uiState.isSynthesizing) onLoadEditing(pkg) },
                            label = pkg.name,
                            accent = accent
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioModality.entries.filter { it != StudioModality.AUTOMATIC }.forEach { mod ->
                        OrbitFilterChip(
                            selected = selectedModality == mod,
                            onClick = { onSelectModality(mod) },
                            label = mod.label,
                            accent = accent,
                            modifier = Modifier.testTag("studio_mode_${mod.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 2. Live Embedded Real-Time Preview (always visible in Manual & Hybrid, or below Auto synthesis)
        if (showOutput) {
            item {
                AtelierLivePreviewDeck(
                    pkg = editing,
                    isGlobalPreviewActive = uiState.previewPackage != null,
                    onToggleGlobalPreview = onToggleGlobalPreview,
                    onJumpToHome = onJumpToHomePreview
                )
            }
        }

        // 3. AI Synthesis / Proposal Card (Automática or Híbrida)
        if (creationOnly || selectedModality == StudioModality.HYBRID) {
            item {
                OrbitPanel(accentColor = accent) {
                    Text(
                        text = if (creationOnly) "Crear una estética nueva" else "Refinar o fusionar con IA",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (creationOnly) {
                            "Describe la estética que quieres crear desde cero o agrega imágenes de referencia."
                        } else {
                            "Refina una estética elegida arriba o selecciona dos bases distintas para fusionarlas."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))

                    AtelierModelPickerButton(uiState, onChooseGenerationModel, accent)
                    Spacer(Modifier.height(8.dp))

                    if (!creationOnly && uiState.isLabEditing) {
                        OrbitAdaptiveTextField(
                            value = refineInput,
                            onValueChange = { refineInput = it },
                            placeholder = "Refinar '${editing.name}': ej. Hazla cromo años 50 con sombras sólidas o tipografía pixel",
                            modifier = Modifier.fillMaxWidth().testTag("atelier_hybrid_refine_input"),
                            maxLines = 3
                        )
                        Spacer(Modifier.height(8.dp))
                        OrbitActionButton(
                            text = if (uiState.isSynthesizing) "Refinando con IA..." else "Refinar '${editing.name}' con IA",
                            icon = Icons.Default.AutoFixHigh,
                            enabled = refineInput.isNotBlank() && uiState.selectedGenerationModel != null &&
                                !uiState.isSynthesizing && !uiState.isResearching,
                            onClick = {
                                val txt = refineInput
                                refineInput = ""
                                onRefineConversation(txt)
                            },
                            accent = accent,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    OrbitAdaptiveTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = if (creationOnly) "Ej. Revista Bauhaus 1968, papel cálido y tipografía Courier" else "Indicaciones para la fusión (opcional)",
                        modifier = Modifier.fillMaxWidth().testTag(if (creationOnly) "atelier_create_prompt" else "aesthetic_lab_fusion_prompt"),
                        maxLines = 4
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!creationOnly) {
                        Text("FUSIONAR DOS BASES", style = MaterialTheme.typography.labelSmall, color = accent)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            basePackages.forEach { pkg ->
                                val selected = baseA?.id == pkg.id || baseB?.id == pkg.id
                                OrbitFilterChip(
                                    selected = selected,
                                    onClick = {
                                        when {
                                            baseA?.id == pkg.id -> baseA = null
                                            baseB?.id == pkg.id -> baseB = null
                                            baseA == null -> baseA = pkg
                                            else -> baseB = pkg
                                        }
                                    },
                                    label = pkg.name,
                                    accent = accent
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onPickImage) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Adjuntar imágenes", tint = accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Referencias (${uiState.referenceImages.size})", color = accent)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Coherencia", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = autoCoherence, onCheckedChange = { autoCoherence = it })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Investigar con Tavily Web",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = if (integrationStatus.tavilyConfigured) {
                                    "Busca referencias reales antes de generar los tokens 10D"
                                } else {
                                    "Agrega tu Tavily API Key en Llaves para investigar la web"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary
                            )
                        }
                        Switch(
                            checked = useWebTavily && integrationStatus.tavilyConfigured,
                            onCheckedChange = { useWebTavily = it },
                            enabled = integrationStatus.tavilyConfigured,
                            modifier = Modifier.testTag("atelier_studio_tavily_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Arte conceptual opcional · Gemini Nano Banana 3 (modelo de imagen separado)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(checked = genArt, onCheckedChange = { genArt = it })
                    }
                    if (uiState.referenceImages.isNotEmpty()) {
                        ReferenceStrip(uiState.referenceImages, onRemoveImage, accent)
                        Spacer(Modifier.height(8.dp))
                    }
                    OrbitActionButton(
                        text = when {
                            uiState.isSynthesizing -> "Generando…"
                            creationOnly -> "Crear estética"
                            else -> "Fusionar estéticas"
                        },
                        icon = Icons.Default.AutoAwesome,
                        enabled = (if (creationOnly) prompt.isNotBlank() || uiState.referenceImages.isNotEmpty()
                            else baseA != null && baseB != null && baseA?.id != baseB?.id) &&
                            uiState.selectedGenerationModel != null && !uiState.isSynthesizing && !uiState.isResearching,
                        onClick = {
                            if (creationOnly) {
                                onSynthesize(prompt, null, null, genArt, autoCoherence, useWebTavily && integrationStatus.tavilyConfigured)
                            } else {
                                val first = baseA
                                val second = baseB
                                if (first != null && second != null && first.id != second.id) {
                                    onSynthesize(prompt.ifBlank { "Fusiona estas dos estéticas" }, first, second, genArt, autoCoherence, useWebTavily && integrationStatus.tavilyConfigured)
                                }
                            }
                        },
                        accent = accent,
                        modifier = Modifier.fillMaxWidth().testTag(if (creationOnly) "atelier_create_submit" else "aesthetic_lab_fusion_submit")
                    )
                }
            }
        }

        val tavilySources = uiState.researchDossier?.sources.orEmpty()
        if (showOutput && (tavilySources.isNotEmpty() || editing.sourceAttribution.contains("Tavily", ignoreCase = true))) {
            item {
                OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = editing.sourceAttribution.ifBlank { "Respaldo Tavily Web" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    if (editing.originSummary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = editing.originSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (tavilySources.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        tavilySources.take(4).forEach { src ->
                            Text(
                                text = "• ${src.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (src.url.startsWith("http")) {
                                            runCatching { uriHandler.openUri(src.url) }
                                        }
                                    }
                                    .padding(vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        (if (showOutput) uiState.conceptArtworkBitmap else null)?.let { bmp ->
            item {
                OrbitPanel(accentColor = accent) {
                    Text("ARTE CONCEPTUAL VINCULADO AL PAQUETE", style = MaterialTheme.typography.labelSmall, color = accent)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Este arte se guardará automáticamente como fondo propio al guardar o instalar la estética.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Arte conceptual estético",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(170.dp).clip(aes.chipShape())
                    )
                }
            }
        }

        // 4. Granular 10-Dimension Manual Controls (Manual or Híbrida)
        if (!creationOnly && showOutput) {
            item {
                OrbitPanel(accentColor = accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Edición Granular (10D)", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                        if (uiState.canUndo) {
                            IconButton(
                                onClick = onUndo,
                                modifier = Modifier.testTag("atelier_undo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Deshacer cambio", tint = c.secondary)
                            }
                        }
                        TextButton(onClick = onApplyCoherence) {
                            Text("Coherencia", color = accent)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OrbitAdaptiveTextField(
                        value = editing.name,
                        onValueChange = { v -> onUpdateEditing { it.copy(name = v.take(60)) } },
                        label = "Nombre de la estética",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudioDimension.entries.forEachIndexed { idx, dim ->
                            OrbitFilterChip(
                                selected = activeDimension == idx,
                                onClick = { activeDimension = idx },
                                label = dim.label,
                                accent = accent
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    val dim = StudioDimension.entries.getOrElse(activeDimension) { StudioDimension.COLORS }
                    when (dim) {
                        StudioDimension.COLORS -> ColorsDimensionEditor(
                            editing = editing,
                            onPickColor = { key, hex -> colorPickerTarget = key to hex },
                            onUpdate = onUpdateEditing
                        )
                        StudioDimension.TYPOGRAPHY -> TypographyDimensionEditor(editing, accent, onUpdateEditing)
                        StudioDimension.GEOMETRY -> GeometryDimensionEditor(editing, onUpdateEditing)
                        StudioDimension.MATERIALS -> MaterialsDimensionEditor(editing, accent, onUpdateEditing)
                        StudioDimension.LIGHTING -> LightingDimensionEditor(editing, onUpdateEditing)
                        StudioDimension.ICONOGRAPHY -> IconographyDimensionEditor(editing, accent, onUpdateEditing)
                        StudioDimension.BACKGROUNDS -> BackgroundsDimensionEditor(editing, accent, onUpdateEditing)
                        StudioDimension.ANIMATIONS -> AnimationsDimensionEditor(editing, accent, onUpdateEditing)
                        StudioDimension.DISTRIBUTION -> DistributionDimensionEditor(editing, accent, onUpdateEditing)
                        StudioDimension.PILLARS -> PillarsDimensionEditor(
                            editing = editing,
                            accent = accent,
                            onPickColor = { key, hex -> colorPickerTarget = key to hex },
                            onUpdate = onUpdateEditing
                        )
                    }
                }
            }
        }

        // Save only an actual result or a package loaded in the separate laboratory.
        if (showOutput) item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                if (!creationOnly && uiState.canUndo) {
                    OrbitActionButton(
                        text = "Deshacer último cambio (${uiState.undoStack.size})",
                        icon = Icons.AutoMirrored.Filled.Undo,
                        onClick = onUndo,
                        accent = c.secondary,
                        modifier = Modifier.fillMaxWidth().testTag("atelier_undo_action_button")
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OrbitActionButton(
                        text = "Guardar Borrador",
                        icon = Icons.Default.Save,
                        onClick = { onSaveDraft(editing) },
                        accent = c.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    OrbitActionButton(
                        text = "Guardar e Instalar",
                        icon = Icons.Default.Check,
                        onClick = { onSaveAndInstall(editing) },
                        accent = accent,
                        modifier = Modifier.weight(1f).testTag("atelier_save_install_button")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OrbitActionButton(
                        text = "Fondo Generativo",
                        icon = Icons.Default.Wallpaper,
                        onClick = { onGenerateWallpaper(editing) },
                        accent = editing.colors.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    OrbitActionButton(
                        text = "Crear Póster",
                        icon = Icons.Default.AutoAwesome,
                        onClick = { onCreatePoster(editing) },
                        accent = editing.colors.secondary,
                        modifier = Modifier.weight(1f).testTag("atelier_studio_create_poster")
                    )
                }
            }
        }
    }

    colorPickerTarget?.let { (key, hex) ->
        OrbitColorPickerDialog(
            title = "Color: $key",
            initialHex = hex,
            onSelectHex = { chosen ->
                onUpdateEditing { applyColorKey(it, key, chosen) }
                colorPickerTarget = null
            },
            onDismiss = { colorPickerTarget = null }
        )
    }
}

private fun applyColorKey(pkg: AestheticPackage, key: String, hex: String): AestheticPackage = when (key) {
    "Fondo 1" -> pkg.copy(colors = pkg.colors.copy(backgroundHex = hex))
    "Fondo 2" -> pkg.copy(colors = pkg.colors.copy(backgroundSecondaryHex = hex))
    "Superficie" -> pkg.copy(colors = pkg.colors.copy(surfaceHex = hex))
    "Elevada" -> pkg.copy(colors = pkg.colors.copy(surfaceElevatedHex = hex))
    "Primario" -> pkg.copy(colors = pkg.colors.copy(primaryHex = hex))
    "Sobre Primario" -> pkg.copy(colors = pkg.colors.copy(onPrimaryHex = hex))
    "Secundario" -> pkg.copy(colors = pkg.colors.copy(secondaryHex = hex))
    "Terciario" -> pkg.copy(colors = pkg.colors.copy(tertiaryHex = hex))
    "Texto Principal" -> pkg.copy(colors = pkg.colors.copy(textPrimaryHex = hex))
    "Texto Secundario" -> pkg.copy(colors = pkg.colors.copy(textSecondaryHex = hex))
    "Borde" -> pkg.copy(colors = pkg.colors.copy(borderHex = hex))
    "Brillo / Glow" -> pkg.copy(colors = pkg.colors.copy(glowHex = hex))
    "Intelligence" -> pkg.copy(departmentAccents = pkg.departmentAccents.copy(intelligenceHex = hex))
    "Atelier" -> pkg.copy(departmentAccents = pkg.departmentAccents.copy(atelierHex = hex))
    "Music" -> pkg.copy(departmentAccents = pkg.departmentAccents.copy(musicHex = hex))
    "Singulus" -> pkg.copy(departmentAccents = pkg.departmentAccents.copy(singulusHex = hex))
    else -> pkg
}

@Composable
private fun ColorsDimensionEditor(
    editing: AestheticPackage,
    onPickColor: (String, String) -> Unit,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val col = editing.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RowSwitch("Tema oscuro (Dark Mode)", col.isDark) { d ->
            onUpdate { it.copy(colors = it.colors.copy(isDark = d)) }
        }
        val pairs = listOf(
            "Fondo 1" to col.backgroundHex,
            "Fondo 2" to col.backgroundSecondaryHex,
            "Superficie" to col.surfaceHex,
            "Elevada" to col.surfaceElevatedHex,
            "Primario" to col.primaryHex,
            "Sobre Primario" to col.onPrimaryHex,
            "Secundario" to col.secondaryHex,
            "Terciario" to col.tertiaryHex,
            "Texto Principal" to col.textPrimaryHex,
            "Texto Secundario" to col.textSecondaryHex,
            "Borde" to col.borderHex,
            "Brillo / Glow" to col.glowHex
        )
        pairs.chunked(2).forEach { rowPairs ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowPairs.forEach { (label, hex) ->
                    ColorTokenChip(label, hex, onClick = { onPickColor(label, hex) }, modifier = Modifier.weight(1f))
                }
            }
        }
        LabeledSlider("Ángulo de gradiente", editing.lighting.gradientAngleDeg, 0f..360f, "${editing.lighting.gradientAngleDeg.roundToInt()}°") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(gradientAngleDeg = v)) }
        }
        LabeledSlider("Intensidad gradiente", editing.lighting.gradientIntensity, 0f..1f, "${(editing.lighting.gradientIntensity * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(gradientIntensity = v)) }
        }
    }
}

@Composable
private fun TypographyDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val t = editing.typography
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Fuente de Títulos", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OrbitFontChoice.entries.forEach { f ->
                OrbitFilterChip(t.displayFont == f, { onUpdate { it.copy(typography = it.typography.copy(displayFont = f)) } }, f.label, accent = accent)
            }
        }
        Text("Fuente de Cuerpo", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OrbitFontChoice.entries.forEach { f ->
                OrbitFilterChip(t.bodyFont == f, { onUpdate { it.copy(typography = it.typography.copy(bodyFont = f)) } }, f.label, accent = accent)
            }
        }
        Text("Fuente Monoespaciada / Etiquetas", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OrbitFontChoice.entries.forEach { f ->
                OrbitFilterChip(t.monoFont == f, { onUpdate { it.copy(typography = it.typography.copy(monoFont = f)) } }, f.label, accent = accent)
            }
        }
        LabeledSlider("Peso de títulos", t.displayWeight.toFloat(), 300f..900f, "${t.displayWeight}") { v ->
            onUpdate { it.copy(typography = it.typography.copy(displayWeight = (v / 100f).roundToInt() * 100)) }
        }
        LabeledSlider("Escala tipográfica", t.fontScale, 0.8f..1.35f, "${(t.fontScale * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(typography = it.typography.copy(fontScale = v)) }
        }
        LabeledSlider("Proporción de títulos (Display Scale)", t.displayScaleMultiplier, 0.90f..1.40f, "${(t.displayScaleMultiplier * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(typography = it.typography.copy(displayScaleMultiplier = v)) }
        }
        LabeledSlider("Espaciado de letras (Tracking)", t.displayLetterSpacingSp, -1.5f..3.5f, "${"%.1f".format(t.displayLetterSpacingSp)} sp") { v ->
            onUpdate { it.copy(typography = it.typography.copy(displayLetterSpacingSp = v)) }
        }
        RowSwitch("Encabezados en MAYÚSCULAS", t.uppercaseHeaders) { u ->
            onUpdate { it.copy(typography = it.typography.copy(uppercaseHeaders = u)) }
        }
    }
}

@Composable
private fun GeometryDimensionEditor(
    editing: AestheticPackage,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val s = editing.shapes
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabeledSlider("Radio de tarjetas", s.cardCornerDp.toFloat(), 0f..32f, "${s.cardCornerDp} dp") { v ->
            onUpdate { it.copy(shapes = it.shapes.copy(cardCornerDp = v.roundToInt())) }
        }
        LabeledSlider("Radio de botones", s.buttonCornerDp.toFloat(), 0f..28f, "${s.buttonCornerDp} dp") { v ->
            onUpdate { it.copy(shapes = it.shapes.copy(buttonCornerDp = v.roundToInt())) }
        }
        LabeledSlider("Radio de chips e inputs", s.chipCornerDp.toFloat(), 0f..24f, "${s.chipCornerDp} dp") { v ->
            onUpdate { it.copy(shapes = it.shapes.copy(chipCornerDp = v.roundToInt())) }
        }
        LabeledSlider("Grosor de bordes", s.borderWidthDp, 0f..4f, "${"%.1f".format(s.borderWidthDp)} dp") { v ->
            onUpdate { it.copy(shapes = it.shapes.copy(borderWidthDp = v)) }
        }
        LabeledSlider("Opacidad de bordes", s.borderAlpha, 0f..1f, "${(s.borderAlpha * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(shapes = it.shapes.copy(borderAlpha = v)) }
        }
        LabeledSlider("Sombra sólida desplazada (Retro/Brutal)", s.hardShadowOffsetDp.toFloat(), 0f..8f, "${s.hardShadowOffsetDp} dp") { v ->
            onUpdate { it.copy(shapes = it.shapes.copy(hardShadowOffsetDp = v.roundToInt())) }
        }
        RowSwitch("Esquinas recortadas 45° (CutCorner)", s.cutCorners) { cc ->
            onUpdate { it.copy(shapes = it.shapes.copy(cutCorners = cc)) }
        }
    }
}

@Composable
private fun MaterialsDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Estilo de Marco Estructural", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AestheticFrameStyle.entries.forEach { fs ->
                OrbitFilterChip(editing.frameStyle == fs, { onUpdate { it.copy(frameStyle = fs) } }, fs.label, accent = accent)
            }
        }
        Text("Material de Superficie", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SurfaceTreatment.entries.forEach { st ->
                OrbitFilterChip(editing.surfaceTreatment == st, { onUpdate { it.copy(surfaceTreatment = st) } }, st.label, accent = accent)
            }
        }
        LabeledSlider("Transparencia de tarjetas", editing.colors.surfaceAlpha, 0.35f..1f, "${(editing.colors.surfaceAlpha * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(colors = it.colors.copy(surfaceAlpha = v)) }
        }
        Text("Textura Superficial", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SurfaceTextureOverlay.entries.forEach { tx ->
                OrbitFilterChip(editing.layout.surfaceTexture == tx, { onUpdate { it.copy(layout = it.layout.copy(surfaceTexture = tx)) } }, tx.label, accent = accent)
            }
        }
        LabeledSlider("Intensidad de textura", editing.layout.textureIntensity, 0f..1f, "${(editing.layout.textureIntensity * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(layout = it.layout.copy(textureIntensity = v)) }
        }
        LabeledSlider("Tinte cristal / blur", editing.lighting.blurTintStrength, 0f..1f, "${(editing.lighting.blurTintStrength * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(blurTintStrength = v)) }
        }
    }
}

@Composable
private fun LightingDimensionEditor(
    editing: AestheticPackage,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val l = editing.lighting
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabeledSlider("Elevación de sombra difusa", l.shadowElevationDp.toFloat(), 0f..24f, "${l.shadowElevationDp} dp") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(shadowElevationDp = v.roundToInt())) }
        }
        LabeledSlider("Resplandor Neón / Bloom", l.glowIntensity, 0f..1f, "${(l.glowIntensity * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(glowIntensity = v)) }
        }
        LabeledSlider("Reflejo especular (Gel / Cromo)", l.specularHighlightStrength, 0f..1f, "${(l.specularHighlightStrength * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(specularHighlightStrength = v)) }
        }
        LabeledSlider("Viñeta periférica (Lomo / Retro)", l.vignetteStrength, 0f..1f, "${(l.vignetteStrength * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(lighting = it.lighting.copy(vignetteStrength = v)) }
        }
    }
}

@Composable
private fun IconographyDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val ic = editing.iconography
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Estilo de Iconos", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("OUTLINED" to "Outlined", "FILLED" to "Relleno", "ROUNDED" to "Redondeado", "SHARP" to "Afilado").forEach { (k, lbl) ->
                OrbitFilterChip(ic.iconStyleName == k, { onUpdate { it.copy(iconography = it.iconography.copy(iconStyleName = k)) } }, lbl, accent = accent)
            }
        }
        LabeledSlider("Tamaño de iconos", ic.iconSizeDp.toFloat(), 16f..30f, "${ic.iconSizeDp} dp") { v ->
            onUpdate { it.copy(iconography = it.iconography.copy(iconSizeDp = v.roundToInt())) }
        }
        Text("Ornamentos en Paneles y Cabeceras", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AestheticOrnamentStyle.entries.forEach { orn ->
                OrbitFilterChip(ic.ornamentStyle == orn, { onUpdate { it.copy(iconography = it.iconography.copy(ornamentStyle = orn)) } }, orn.label, accent = accent)
            }
        }
    }
}

@Composable
private fun BackgroundsDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Patrón Ambiental", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BackgroundPattern.entries.forEach { bp ->
                OrbitFilterChip(editing.backgroundPattern == bp, { onUpdate { it.copy(backgroundPattern = bp) } }, bp.label, accent = accent)
            }
        }
        LabeledSlider("Intensidad del patrón", editing.layout.patternIntensity, 0f..1f, "${(editing.layout.patternIntensity * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(layout = it.layout.copy(patternIntensity = v)) }
        }
    }
}

@Composable
private fun AnimationsDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val mo = editing.motion
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Curva de Movimiento", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MotionStyle.entries.forEach { ms ->
                OrbitFilterChip(editing.motionStyle == ms, { onUpdate { it.copy(motionStyle = ms) } }, ms.label, accent = accent)
            }
        }
        LabeledSlider("Velocidad de animaciones", mo.speedMultiplier, 0.3f..2f, "${(mo.speedMultiplier * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(motion = it.motion.copy(speedMultiplier = v)) }
        }
        LabeledSlider("Rebote al pulsar tarjetas/botones", mo.pressBounceScale, 0.88f..1f, "${(mo.pressBounceScale * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(motion = it.motion.copy(pressBounceScale = v)) }
        }
        RowSwitch("Animación ambiental continua", mo.enableAmbientAnimation) { en ->
            onUpdate { it.copy(motion = it.motion.copy(enableAmbientAnimation = en)) }
        }
    }
}

@Composable
private fun DistributionDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val la = editing.layout
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LabeledSlider("Densidad de componentes", la.densityMultiplier, 0.7f..1.35f, "${(la.densityMultiplier * 100).roundToInt()}%") { v ->
            onUpdate { it.copy(layout = it.layout.copy(densityMultiplier = v)) }
        }
        LabeledSlider("Márgenes de pantalla", la.screenPaddingDp.toFloat(), 8f..28f, "${la.screenPaddingDp} dp") { v ->
            onUpdate { it.copy(layout = it.layout.copy(screenPaddingDp = v.roundToInt())) }
        }
        LabeledSlider("Separación entre elementos", la.itemGapDp.toFloat(), 4f..24f, "${la.itemGapDp} dp") { v ->
            onUpdate { it.copy(layout = it.layout.copy(itemGapDp = v.roundToInt())) }
        }
        Text("Composición de Home", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HomeLayoutStyle.entries.forEach { hl ->
                OrbitFilterChip(editing.homeLayout == hl, { onUpdate { it.copy(homeLayout = hl) } }, hl.label, accent = accent)
            }
        }
        Text("Posición y Estilo de Navegación", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("LEFT" to "Izquierda", "RIGHT" to "Derecha", "TOP" to "Superior", "BOTTOM" to "Inferior").forEach { (k, lbl) ->
                OrbitFilterChip(la.navPositionName == k, { onUpdate { it.copy(layout = it.layout.copy(navPositionName = k)) } }, lbl, accent = accent)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NavChromeStyle.entries.forEach { nc ->
                OrbitFilterChip(editing.navChrome == nc, { onUpdate { it.copy(navChrome = nc) } }, nc.label, accent = accent)
            }
        }
        RowSwitch("Mostrar etiquetas en barra nav", la.navShowLabels) { lbl ->
            onUpdate { it.copy(layout = it.layout.copy(navShowLabels = lbl)) }
        }
        Text("Columnas de Pilares & Barra de Búsqueda", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 4).forEach { cols ->
                OrbitFilterChip(la.pillarColumns == cols, { onUpdate { it.copy(layout = it.layout.copy(pillarColumns = cols)) } }, "$cols Col", accent = accent)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("FROSTED_PILL" to "Cristal Pill", "OUTLINED_BOX" to "Caja Borde", "MINIMAL_LINE" to "Línea", "SOLID_CARD" to "Sólida").forEach { (k, lbl) ->
                OrbitFilterChip(la.searchBarStyleName == k, { onUpdate { it.copy(layout = it.layout.copy(searchBarStyleName = k)) } }, lbl, accent = accent)
            }
        }
    }
}

@Composable
private fun PillarsDimensionEditor(
    editing: AestheticPackage,
    accent: Color,
    onPickColor: (String, String) -> Unit,
    onUpdate: ((AestheticPackage) -> AestheticPackage) -> Unit
) {
    val la = editing.layout
    val da = editing.departmentAccents
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Intelligence · Diseño de Chat", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("BUBBLES" to "Burbujas", "TERMINAL" to "Terminal", "EDITORIAL" to "Editorial").forEach { (k, lbl) ->
                OrbitFilterChip(la.intelligenceChatLayout == k, { onUpdate { it.copy(layout = it.layout.copy(intelligenceChatLayout = k)) } }, lbl, accent = accent)
            }
        }
        Text("Music · Reproductor & Controles", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("COSMIC_CARD" to "Cosmic Card", "VINYL_ORBIT" to "Vinilo", "STUDIO_DECK" to "Studio Deck", "MINIMAL_BAR" to "Minimal").forEach { (k, lbl) ->
                OrbitFilterChip(la.musicPlayerLayout == k, { onUpdate { it.copy(layout = it.layout.copy(musicPlayerLayout = k)) } }, lbl, accent = accent)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("FILLED_CIRCLE" to "Círculo", "GLASS_PILL" to "Cristal", "OUTLINE_SHARP" to "Borde Fino").forEach { (k, lbl) ->
                OrbitFilterChip(la.musicControlStyle == k, { onUpdate { it.copy(layout = it.layout.copy(musicControlStyle = k)) } }, lbl, accent = accent)
            }
        }
        Text("Singulus · Galería de Identidades", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("LIST" to "Lista", "GRID" to "Cuadrícula", "SPOTLIGHT" to "Spotlight").forEach { (k, lbl) ->
                OrbitFilterChip(la.singulusGalleryLayout == k, { onUpdate { it.copy(layout = it.layout.copy(singulusGalleryLayout = k)) } }, lbl, accent = accent)
            }
        }
        Text("Atelier · Catálogo de Estéticas", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("CARDS" to "Tarjetas", "COMPACT_GRID" to "Compacta", "MAGAZINE" to "Revista").forEach { (k, lbl) ->
                OrbitFilterChip(la.atelierCatalogLayout == k, { onUpdate { it.copy(layout = it.layout.copy(atelierCatalogLayout = k)) } }, lbl, accent = accent)
            }
        }
        Text("Colores Propios por Pilar", style = MaterialTheme.typography.labelSmall, color = accent)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ColorTokenChip("Intelligence", da.intelligenceHex, { onPickColor("Intelligence", da.intelligenceHex) }, Modifier.weight(1f))
            ColorTokenChip("Atelier", da.atelierHex, { onPickColor("Atelier", da.atelierHex) }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ColorTokenChip("Music", da.musicHex, { onPickColor("Music", da.musicHex) }, Modifier.weight(1f))
            ColorTokenChip("Singulus", da.singulusHex, { onPickColor("Singulus", da.singulusHex) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ColorTokenChip(
    label: String,
    hex: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val parsed = parseHexColor(hex, c.primary)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(aes.chipShape())
            .background(c.surfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, c.border, aes.chipShape())
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(parsed)
                .border(1.dp, c.textPrimary.copy(alpha = 0.5f), CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.textPrimary, maxLines = 1)
            Text(hex.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = c.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = c.primary, activeTrackColor = c.primary)
        )
    }
}

@Composable
private fun RowSwitch(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalOrbitAesthetic.current.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReferenceStrip(images: List<Bitmap>, onRemove: (Int) -> Unit, accent: Color) {
    val c = LocalOrbitAesthetic.current.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        images.forEachIndexed { idx, bmp ->
            Box(modifier = Modifier.size(64.dp)) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Referencia visual",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(LocalOrbitAesthetic.current.chipShape()).border(1.dp, accent, LocalOrbitAesthetic.current.chipShape())
                )
                IconButton(
                    onClick = { onRemove(idx) },
                    modifier = Modifier.align(Alignment.TopEnd).size(22.dp).background(c.background.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Quitar", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}
