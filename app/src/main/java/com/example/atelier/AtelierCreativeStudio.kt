package com.example.atelier

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.network.SecretsConfig
import com.example.customization.OrbitColorPickerDialog
import com.example.customization.OrbitDynamicBackground
import com.example.customization.OrbitPresetProfiles
import com.example.customization.OrbitProfileThemeRoot
import com.example.customization.resolveOrbitIcon
import kotlin.math.roundToInt

private enum class CreativeTool(val label: String) {
    CANVAS("Canvas"), COMPONENTS("Components"), PALETTE("Paleta"), MOTION("Motion"),
    MOODBOARD("Moodboard"), TYPOGRAPHY("Typography"), ICONS("Icon Studio"),
    MATERIALS("Materiales"), LIGHTING("Iluminación"), SCREENS("Pantallas"), AUDIT("Accesibilidad")
}

@Composable
fun AtelierCreativeStudio(
    viewModel: AtelierViewModel,
    onJumpToHomePreview: () -> Unit,
    onApplied: (AestheticPackage) -> Unit,
    modifier: Modifier = Modifier
) {
    val draft by viewModel.creativeDraft.collectAsStateWithLifecycle()
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val actionBusy by viewModel.creativeBusy.collectAsStateWithLifecycle()
    val models by viewModel.creativeModels.collectAsStateWithLifecycle()
    val integrations by SecretsConfig.statusFlow.collectAsStateWithLifecycle()
    val initial = draft
    if (initial == null) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val pkg = initial.packageDraft
    val busy = actionBusy || ui.isSynthesizing
    val accent = LocalOrbitAesthetic.current.departmentAccents.atelier
    val colors = LocalOrbitAesthetic.current.colors
    var tool by rememberSaveable { mutableStateOf(CreativeTool.CANVAS) }
    var comparison by rememberSaveable { mutableStateOf(false) }
    var economy by rememberSaveable { mutableStateOf(false) }
    var resetConfirm by rememberSaveable { mutableStateOf(false) }
    var colorTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var screen by rememberSaveable { mutableStateOf("Home") }
    var modelQuery by rememberSaveable { mutableStateOf("") }
    var modelPicker by rememberSaveable { mutableStateOf(false) }
    val neutral = remember { newAtelierPackage() }
    val edit: ((AestheticPackage) -> AestheticPackage) -> Unit = viewModel::editCreative
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) {
        viewModel.importCreativeReferences(it)
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("atelier_creative_studio"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Creative Studio", style = MaterialTheme.typography.headlineSmall)
                Text("Crea una identidad nueva. Tu trabajo se autoguarda en este dispositivo.", color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(pkg.name, { v -> edit { it.copy(name = v.take(60)) } },
                    label = "Nombre de la estética", singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { viewModel.updateCreative { it.undoEdit() } }, enabled = !busy && initial.undo.isNotEmpty()) { Text("Deshacer") }
                    TextButton(onClick = { viewModel.updateCreative { it.redoEdit() } }, enabled = !busy && initial.redo.isNotEmpty()) { Text("Rehacer") }
                    TextButton(onClick = { resetConfirm = true }, enabled = !busy) { Text("Nuevo lienzo") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CreativeTool.entries.forEach { t ->
                    OrbitFilterChip(tool == t, { tool = t }, t.label, accent = accent,
                        modifier = Modifier.testTag("atelier_creative_${t.name.lowercase()}"))
                }
            }
        }
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(10.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Home", "Intelligence", "Music", "Singulus", "Atelier").forEach { name ->
                        OrbitFilterChip(screen == name, { screen = name }, name, accent = accent)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { comparison = !comparison }) {
                        Text(if (comparison) "Ver propuesta" else "Comparar con base")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { economy = !economy }) { Text(if (economy) "Ahorro ON" else "Ahorro OFF") }
                }
                val shown = if (comparison) neutral else pkg
                AtelierSelectableCanvas(
                    pkg = if (economy) shown.copy(
                        motion = shown.motion.copy(enableAmbientAnimation = false),
                        layout = shown.layout.copy(patternIntensity = 0f, textureIntensity = 0f)
                    ) else shown,
                    screen = screen,
                    selected = tool,
                    onSelect = { tool = it }
                )
                Text(if (comparison) "Antes · base neutra" else "Después · ${pkg.name}",
                    color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            OrbitPanel(accentColor = accent) {
                Text(tool.label, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (busy) {
                    Text("Espera a que termine la operación para editar.", color = colors.textSecondary)
                } else when (tool) {
                    CreativeTool.CANVAS -> {
                        Text("Selecciona un elemento del lienzo para editar sus propiedades.", style = MaterialTheme.typography.bodySmall)
                        OrbitAdaptiveTextField(pkg.subtitle, { v -> edit { it.copy(subtitle = v.take(160)) } },
                            label = "Subtítulo", modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OrbitAdaptiveTextField(pkg.visualPhilosophy, { v -> edit { it.copy(visualPhilosophy = v.take(2000)) } },
                            label = "Dirección artística", modifier = Modifier.fillMaxWidth())
                        DistributionDimensionEditor(pkg, accent, edit)
                    }
                    CreativeTool.COMPONENTS -> GeometryDimensionEditor(pkg, edit)
                    CreativeTool.PALETTE -> ColorsDimensionEditor(pkg, { k, hex -> colorTarget = k to hex }, edit)
                    CreativeTool.MOTION -> AnimationsDimensionEditor(pkg, accent, edit)
                    CreativeTool.TYPOGRAPHY -> {
                        TypographyDimensionEditor(pkg, accent, edit)
                        LabeledSlider("Peso del cuerpo", pkg.typography.bodyWeight.toFloat(), 300f..800f,
                            pkg.typography.bodyWeight.toString()) { v ->
                            edit { it.copy(typography = it.typography.copy(bodyWeight = (v / 100).roundToInt() * 100)) }
                        }
                    }
                    CreativeTool.ICONS -> IconographyDimensionEditor(pkg, accent, edit)
                    CreativeTool.MATERIALS -> {
                        MaterialsDimensionEditor(pkg, accent, edit)
                        Spacer(Modifier.height(8.dp))
                        BackgroundsDimensionEditor(pkg, accent, edit)
                    }
                    CreativeTool.LIGHTING -> LightingDimensionEditor(pkg, edit)
                    CreativeTool.SCREENS -> PillarsDimensionEditor(pkg, accent, { k, hex -> colorTarget = k to hex }, edit)
                    CreativeTool.AUDIT -> {
                        val audit = remember(pkg) { atelierContrastAudit(pkg) }
                        Text("${audit.count { it.passes }}/${audit.size} pares cumplen contraste 4.5:1.",
                            style = MaterialTheme.typography.bodyMedium)
                        audit.forEach { check ->
                            Text("${check.name} · ${"%.2f".format(check.ratio)}:1 · ${if (check.passes) "OK" else "Revisar"}",
                                color = if (check.passes) colors.textPrimary else MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { edit(::enforceAestheticCoherence) }) { Text("Aplicar coherencia automática") }
                        Text("Auditoría de tokens opacos; comprueba también imágenes, transparencias y pantallas reales.",
                            style = MaterialTheme.typography.labelSmall)
                    }
                    CreativeTool.MOODBOARD -> {
                        Text("Hasta seis referencias privadas. Se enviarán al modelo seleccionado al generar.",
                            style = MaterialTheme.typography.bodySmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(initial.references, key = { it }) { uri ->
                                Column(Modifier.width(112.dp)) {
                                    AsyncImage(model = uri, contentDescription = "Referencia visual",
                                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(100.dp))
                                    TextButton(onClick = { viewModel.removeCreativeReference(uri) }) { Text("Quitar") }
                                }
                            }
                        }
                        TextButton(onClick = { picker.launch("image/*") }, enabled = initial.references.size < AtelierCreativeDraft.REFERENCE_LIMIT) {
                            Text("Importar imágenes (${initial.references.size}/6)")
                        }
                        if (pkg.customWallpaperUri.isNotBlank()) {
                            AsyncImage(model = pkg.customWallpaperUri, contentDescription = "Arte conceptual",
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(160.dp))
                            TextButton(onClick = { edit { it.copy(customWallpaperUri = "") } }) { Text("Quitar fondo conceptual") }
                        }
                        OrbitAdaptiveTextField(initial.brief, { v -> viewModel.updateCreative { it.copy(brief = v.take(4000)) } },
                            label = "Brief creativo", modifier = Modifier.fillMaxWidth(), maxLines = 6)
                        TextButton(onClick = { modelPicker = true }) {
                            Text(if (initial.modelId.isBlank()) "Motor: Gemini (configurado)" else "Motor: ${initial.modelId}")
                        }
                        RowSwitch("Investigar con Tavily", initial.webResearch && integrations.tavilyConfigured) { v ->
                            if (integrations.tavilyConfigured) viewModel.updateCreative { it.copy(webResearch = v) }
                        }
                        if (!integrations.tavilyConfigured) Text("Tavily requiere una clave en Llaves.", style = MaterialTheme.typography.labelSmall)
                        if (initial.webResearch) {
                            Text("Profundidad de investigación")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 3, 12).forEach { cost ->
                                    FilterChip(selected = initial.researchCredits == cost,
                                        onClick = { viewModel.updateCreative { it.copy(researchCredits = cost) } },
                                        label = { Text("$cost créditos") })
                                }
                            }
                        }
                        RowSwitch("Generar fondo conceptual con Gemini", initial.conceptArt) { v ->
                            viewModel.updateCreative { it.copy(conceptArt = v) }
                        }
                        OrbitActionButton("Generar propuesta nueva", onClick = viewModel::generateCreative,
                            enabled = initial.brief.isNotBlank() || initial.references.isNotEmpty(), accent = accent,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            OrbitPanel(accentColor = accent) {
                Text("Prueba y guarda", style = MaterialTheme.typography.titleMedium)
                val previewing = ui.previewPackage?.id == pkg.id
                OrbitActionButton(if (previewing) "Salir de vista previa global" else "Vista previa global",
                    onClick = { if (previewing) viewModel.exitPreview() else viewModel.previewCreative() },
                    enabled = !busy, accent = colors.secondary, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { viewModel.previewCreative(); onJumpToHomePreview() }, enabled = !busy) {
                    Text("Probar en Home")
                }
                OrbitActionButton("Guardar nueva estética", onClick = { viewModel.saveCreative(false) },
                    enabled = !busy && pkg.name.isNotBlank(), accent = accent, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OrbitActionButton("Guardar e instalar", onClick = { viewModel.saveCreative(true, onApplied) },
                    enabled = !busy && pkg.name.isNotBlank(), accent = colors.secondary, modifier = Modifier.fillMaxWidth())
                Text("Al guardar, Canvas comienza un lienzo nuevo. Para editar lo guardado, utiliza Transformation Studio.",
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    if (resetConfirm) AlertDialog(onDismissRequest = { resetConfirm = false },
        title = { Text("¿Comenzar otro lienzo?") },
        text = { Text("Se perderá este borrador y su historial. Las estéticas guardadas no se modifican.") },
        confirmButton = { TextButton(onClick = { viewModel.resetCreative(); resetConfirm = false }) { Text("Crear nuevo") } },
        dismissButton = { TextButton(onClick = { resetConfirm = false }) { Text("Cancelar") } })
    colorTarget?.let { (key, hex) ->
        OrbitColorPickerDialog(title = "Color: $key", initialHex = hex,
            onSelectHex = { chosen -> edit { applyColorKey(it, key, chosen) }; colorTarget = null },
            onDismiss = { colorTarget = null })
    }
    androidx.compose.runtime.LaunchedEffect(modelPicker) {
        if (modelPicker && integrations.openRouterConfigured) viewModel.refreshCreativeModels()
    }
    if (modelPicker) AlertDialog(
        onDismissRequest = { modelPicker = false },
        title = { Text("Motor creativo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { viewModel.updateCreative { it.copy(modelId = "") }; modelPicker = false }) { Text("Gemini (predeterminado)") }
                TextButton(onClick = viewModel::refreshCreativeModels, enabled = integrations.openRouterConfigured) { Text("Cargar catálogo OpenRouter") }
                if (!integrations.openRouterConfigured) Text("Configura OpenRouter en Llaves para utilizar otros modelos.")
                OutlinedTextField(modelQuery, { modelQuery = it.take(200) }, label = { Text("Buscar o escribir ID exacto") }, singleLine = true)
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(models.filter { (initial.references.isEmpty() || it.supportsVision) &&
                        (it.name.contains(modelQuery, true) || it.id.contains(modelQuery, true)) }.take(60),
                        key = { it.id }) { model ->
                        TextButton(onClick = { viewModel.updateCreative { it.copy(modelId = model.id) }; modelPicker = false }) {
                            Text(model.name)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = integrations.openRouterConfigured && modelQuery.contains("/"),
            onClick = { viewModel.updateCreative { it.copy(modelId = modelQuery.trim()) }; modelPicker = false }) { Text("Usar ID") } },
        dismissButton = { TextButton(onClick = { modelPicker = false }) { Text("Cerrar") } }
    )
}

/** Native components with selectable regions and representative department compositions. */
@Composable
private fun AtelierSelectableCanvas(
    pkg: AestheticPackage,
    screen: String,
    selected: CreativeTool,
    onSelect: (CreativeTool) -> Unit
) {
    val previewProfile = remember(pkg) { OrbitPresetProfiles.fromAestheticPackage(pkg) }
    var sampleChecked by remember { mutableStateOf(true) }
    var sampleText by remember { mutableStateOf("") }
    OrbitProfileThemeRoot(profile = previewProfile) {
        val c = LocalOrbitAesthetic.current.colors
        val dept = when (screen) {
            "Intelligence" -> pkg.departmentAccents.intelligence
            "Music" -> pkg.departmentAccents.music
            "Singulus" -> pkg.departmentAccents.singulus
            "Atelier" -> pkg.departmentAccents.atelier
            else -> c.primary
        }
        fun selection(section: CreativeTool) = Modifier
            .border(if (selected == section) 2.dp else 0.dp,
                if (selected == section) dept else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable { onSelect(section) }
        OrbitDynamicBackground(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(pkg.layout.screenPaddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(pkg.layout.itemGapDp.dp)) {
                Row(selection(CreativeTool.ICONS).fillMaxWidth().padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("home", "auto_awesome", "palette", "music_note", "face").forEach { icon ->
                        Icon(resolveOrbitIcon(icon, previewProfile.global.iconStyle), contentDescription = icon,
                            tint = dept, modifier = Modifier.size(pkg.iconography.iconSizeDp.dp))
                    }
                }
                Column(selection(CreativeTool.TYPOGRAPHY).fillMaxWidth().padding(4.dp)) {
                    Text(screen, style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                    Text(pkg.name, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                OrbitPanel(modifier = selection(CreativeTool.COMPONENTS).fillMaxWidth(), accentColor = dept,
                    contentPadding = PaddingValues(10.dp)) {
                    when (screen) {
                        "Intelligence" -> {
                            Text("Conversación · ${pkg.layout.intelligenceChatLayout}", color = dept)
                            OrbitAdaptiveTextField(sampleText, { sampleText = it; onSelect(CreativeTool.COMPONENTS) },
                                placeholder = "Escribe un mensaje", modifier = Modifier.fillMaxWidth())
                        }
                        "Music" -> {
                            Text("Reproductor · ${pkg.layout.musicPlayerLayout}", color = dept)
                            Text("♪  Ahora suena", style = MaterialTheme.typography.titleLarge)
                            OrbitFilterChip(sampleChecked, { sampleChecked = !sampleChecked; onSelect(CreativeTool.MOTION) },
                                if (sampleChecked) "Pausar" else "Reproducir", accent = dept)
                        }
                        "Singulus" -> Text("Identidades · ${pkg.layout.singulusGalleryLayout}", color = dept)
                        "Atelier" -> Text("Catálogo · ${pkg.layout.atelierCatalogLayout}", color = dept)
                        else -> {
                            Text(pkg.homeLayout.label, color = dept)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(pkg.layout.pillarColumns.coerceIn(1, 4)) {
                                    Box(Modifier.weight(1f).height(30.dp).background(dept.copy(alpha = .25f), RoundedCornerShape(6.dp)))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OrbitActionButton("Botón de muestra", onClick = { onSelect(CreativeTool.COMPONENTS) },
                        accent = dept, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Interruptor", modifier = Modifier.weight(1f), color = c.textPrimary)
                        Switch(sampleChecked, { sampleChecked = it; onSelect(CreativeTool.MOTION) })
                    }
                }
                Row(selection(CreativeTool.PALETTE).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(c.background, c.surfaceOpaque, c.primary, c.secondary, c.tertiary).forEach {
                        Box(Modifier.weight(1f).height(28.dp).background(it, RoundedCornerShape(4.dp)))
                    }
                }
            }
        }
    }
}
