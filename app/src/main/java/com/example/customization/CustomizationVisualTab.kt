package com.example.customization

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.atelier.AestheticFrameStyle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.MotionStyle
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitFontChoice
import com.example.atelier.OrbitPanel
import com.example.atelier.SurfaceTextureOverlay
import com.example.atelier.chipShape
import kotlin.math.roundToInt

@Composable
fun VisualGlobalTab(
    profile: OrbitThemeProfile,
    viewModel: OrbitCustomizationViewModel,
    onOpenWallpapersStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val g = profile.global
    val context = LocalContext.current

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.updateGlobal {
                it.copy(
                    wallpaperCustomUri = uri.toString(),
                    wallpaperOpacity = it.wallpaperOpacity.coerceAtLeast(0.55f)
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            CollapsibleConfigCard(
                title = "1. Colores y Gradientes",
                subtitle = "Paleta HEX/RGB manual, modo claro/oscuro y gradientes direccionales",
                initiallyExpanded = true,
                onReset = { viewModel.resetGlobalColors() }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Modo base oscuro", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = g.isDark, onCheckedChange = { v -> viewModel.updateGlobal { it.copy(isDark = v) } })
                }
                ColorTokenRow("Color principal (Primary)", g.primaryHex, OrbitPresetProfiles.cosmicGlass.global.primaryHex) { hex -> viewModel.updateGlobal { it.copy(primaryHex = hex) } }
                ColorTokenRow("Texto sobre principal", g.onPrimaryHex, OrbitPresetProfiles.cosmicGlass.global.onPrimaryHex) { hex -> viewModel.updateGlobal { it.copy(onPrimaryHex = hex) } }
                ColorTokenRow("Color secundario", g.secondaryHex, OrbitPresetProfiles.cosmicGlass.global.secondaryHex) { hex -> viewModel.updateGlobal { it.copy(secondaryHex = hex) } }
                ColorTokenRow("Color terciario / acento", g.tertiaryHex, OrbitPresetProfiles.cosmicGlass.global.tertiaryHex) { hex -> viewModel.updateGlobal { it.copy(tertiaryHex = hex) } }
                ColorTokenRow("Fondo principal", g.backgroundHex, OrbitPresetProfiles.cosmicGlass.global.backgroundHex) { hex -> viewModel.updateGlobal { it.copy(backgroundHex = hex) } }
                ColorTokenRow("Fondo secundario", g.backgroundSecondaryHex, OrbitPresetProfiles.cosmicGlass.global.backgroundSecondaryHex) { hex -> viewModel.updateGlobal { it.copy(backgroundSecondaryHex = hex) } }
                ColorTokenRow("Superficie de tarjetas", g.surfaceHex, OrbitPresetProfiles.cosmicGlass.global.surfaceHex) { hex -> viewModel.updateGlobal { it.copy(surfaceHex = hex) } }
                ColorTokenRow("Superficie elevada", g.surfaceElevatedHex, OrbitPresetProfiles.cosmicGlass.global.surfaceElevatedHex) { hex -> viewModel.updateGlobal { it.copy(surfaceElevatedHex = hex) } }
                ColorTokenRow("Texto principal", g.textPrimaryHex, OrbitPresetProfiles.cosmicGlass.global.textPrimaryHex) { hex -> viewModel.updateGlobal { it.copy(textPrimaryHex = hex) } }
                ColorTokenRow("Texto secundario", g.textSecondaryHex, OrbitPresetProfiles.cosmicGlass.global.textSecondaryHex) { hex -> viewModel.updateGlobal { it.copy(textSecondaryHex = hex) } }
                ColorTokenRow("Color de bordes", g.borderHex, OrbitPresetProfiles.cosmicGlass.global.borderHex) { hex -> viewModel.updateGlobal { it.copy(borderHex = hex) } }
                ColorTokenRow("Color de iluminación / glow", g.glowHex, OrbitPresetProfiles.cosmicGlass.global.glowHex) { hex -> viewModel.updateGlobal { it.copy(glowHex = hex) } }

                Spacer(Modifier.height(10.dp))
                GradientEditorSection("Gradiente de fondo", g.backgroundGradient) { spec ->
                    viewModel.updateGlobal { it.copy(backgroundGradient = spec) }
                }
                Spacer(Modifier.height(10.dp))
                GradientEditorSection("Gradiente de tarjetas", g.cardGradient) { spec ->
                    viewModel.updateGlobal { it.copy(cardGradient = spec) }
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "2. Tipografía y Escala",
                subtitle = "Fuentes de títulos, cuerpo, monoespaciada, pesos y espaciado",
                onReset = { viewModel.resetTypography() }
            ) {
                Text("FUENTE DE TÍTULOS", style = MaterialTheme.typography.labelSmall, color = c.primary)
                FontChoiceRow(g.displayFont) { f -> viewModel.updateGlobal { it.copy(displayFont = f) } }
                Spacer(Modifier.height(6.dp))
                Text("FUENTE DE LECTURA", style = MaterialTheme.typography.labelSmall, color = c.primary)
                FontChoiceRow(g.bodyFont) { f -> viewModel.updateGlobal { it.copy(bodyFont = f) } }
                Spacer(Modifier.height(6.dp))
                Text("FUENTE DE TELEMETRÍA / MONO", style = MaterialTheme.typography.labelSmall, color = c.primary)
                FontChoiceRow(g.monoFont) { f -> viewModel.updateGlobal { it.copy(monoFont = f) } }

                Spacer(Modifier.height(8.dp))
                LabeledFloatSlider("Escala de tamaño", g.fontScale, 0.8f..1.35f, "${(g.fontScale * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(fontScale = v) }
                }
                LabeledFloatSlider("Proporción de títulos", g.displayScaleMultiplier, 0.90f..1.40f, "${(g.displayScaleMultiplier * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(displayScaleMultiplier = v) }
                }
                LabeledFloatSlider("Peso de títulos", g.displayWeight.toFloat(), 300f..900f, "${g.displayWeight}") { v ->
                    viewModel.updateGlobal { it.copy(displayWeight = (v / 100f).roundToInt() * 100) }
                }
                LabeledFloatSlider("Peso de texto", g.bodyWeight.toFloat(), 300f..700f, "${g.bodyWeight}") { v ->
                    viewModel.updateGlobal { it.copy(bodyWeight = (v / 100f).roundToInt() * 100) }
                }
                LabeledFloatSlider("Tracking / espaciado", g.letterSpacingSp, -1.5f..4f, "${"%.1f".format(g.letterSpacingSp)} sp") { v ->
                    viewModel.updateGlobal { it.copy(letterSpacingSp = v) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Encabezados en MAYÚSCULAS", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = g.uppercaseHeaders, onCheckedChange = { v -> viewModel.updateGlobal { it.copy(uppercaseHeaders = v) } })
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "3. Materiales, Bordes y Profundidad",
                subtitle = "Cristal, acrílico, sólido, neón, radios, sombras e iluminación",
                onReset = { viewModel.resetBordersAndMaterials() }
            ) {
                Text("ESTILO DE MARCO / VENTANA", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AestheticFrameStyle.entries.forEach { fs ->
                        FilterChip(
                            selected = g.frameStyle == fs,
                            onClick = { viewModel.updateGlobal { it.copy(frameStyle = fs) } },
                            label = { Text(fs.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("MATERIAL VISUAL DE SUPERFICIES", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VisualMaterialType.entries.forEach { mat ->
                        FilterChip(
                            selected = g.materialType == mat,
                            onClick = { viewModel.updateGlobal { it.copy(materialType = mat) } },
                            label = { Text(mat.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LabeledFloatSlider("Transparencia de superficies", g.surfaceAlpha, 0.15f..1f, "${(g.surfaceAlpha * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(surfaceAlpha = v) }
                }
                LabeledFloatSlider("Radio tarjetas", g.cardCornerDp.toFloat(), 0f..36f, "${g.cardCornerDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(cardCornerDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Radio botones", g.buttonCornerDp.toFloat(), 0f..32f, "${g.buttonCornerDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(buttonCornerDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Radio chips e iconos", g.chipCornerDp.toFloat(), 0f..28f, "${g.chipCornerDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(chipCornerDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Grosor de borde", g.borderWidthDp, 0f..4f, "${"%.1f".format(g.borderWidthDp)} dp") { v ->
                    viewModel.updateGlobal { it.copy(borderWidthDp = v) }
                }
                LabeledFloatSlider("Opacidad de borde", g.borderAlpha, 0f..1f, "${(g.borderAlpha * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(borderAlpha = v) }
                }
                LabeledFloatSlider("Elevación / sombra suave", g.shadowElevationDp.toFloat(), 0f..24f, "${g.shadowElevationDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(shadowElevationDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Sombra sólida brutalista", g.hardShadowOffsetDp.toFloat(), 0f..8f, "${g.hardShadowOffsetDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(hardShadowOffsetDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Iluminación / glow", g.glowIntensity, 0f..1f, "${(g.glowIntensity * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(glowIntensity = v) }
                }
                LabeledFloatSlider("Brillo cristal / desenfoque", g.blurTintStrength, 0f..1f, "${(g.blurTintStrength * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(blurTintStrength = v) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Esquinas recortadas 45°", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = g.cutCorners, onCheckedChange = { v -> viewModel.updateGlobal { it.copy(cutCorners = v) } })
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "4. Iconografía y Animaciones",
                subtitle = "Estilo, tamaño, color de iconos y velocidad de respuesta"
            ) {
                Text("ESTILO DE ICONOS", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrbitIconStyle.entries.forEach { st ->
                        FilterChip(
                            selected = g.iconStyle == st,
                            onClick = { viewModel.updateGlobal { it.copy(iconStyle = st) } },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Tamaño de iconos", g.iconSizeDp.toFloat(), 16f..30f, "${g.iconSizeDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(iconSizeDp = v.roundToInt()) }
                }
                ColorTokenRow("Color fijo de iconos (vacío = automático)", g.iconTintHex.ifBlank { g.primaryHex }) { hex ->
                    viewModel.updateGlobal { it.copy(iconTintHex = hex) }
                }
                if (g.iconTintHex.isNotBlank()) {
                    TextButton(onClick = { viewModel.updateGlobal { it.copy(iconTintHex = "") } }) {
                        Text("Volver a color automático de iconos", color = c.secondary)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("CURVA DE ANIMACIÓN", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MotionStyle.entries.forEach { ms ->
                        FilterChip(
                            selected = g.motionStyle == ms,
                            onClick = { viewModel.updateGlobal { it.copy(motionStyle = ms) } },
                            label = { Text(ms.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Velocidad de transiciones", g.animationSpeedMultiplier, 0.3f..2f, "${"%.1f".format(g.animationSpeedMultiplier)}x") { v ->
                    viewModel.updateGlobal { it.copy(animationSpeedMultiplier = v) }
                }
                LabeledFloatSlider("Rebote al pulsar tarjetas", g.pressBounceScale, 0.90f..1f, "${(g.pressBounceScale * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(pressBounceScale = v) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Animaciones decorativas activas", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = g.enableDecorAnimations, onCheckedChange = { v -> viewModel.updateGlobal { it.copy(enableDecorAnimations = v) } })
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "5. Fondos, Texturas y Densidad",
                subtitle = "Imagen de galería, fondos integrados, patrones geométricos y espaciado"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OrbitActionButton(
                        text = "Elegir imagen",
                        icon = Icons.Default.PhotoLibrary,
                        onClick = { wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    )
                    if (g.wallpaperCustomUri.isNotBlank() || g.wallpaperImageResKey.isNotBlank()) {
                        TextButton(onClick = { viewModel.updateGlobal { it.copy(wallpaperCustomUri = "", wallpaperImageResKey = "") } }) {
                            Text("Quitar fondo", color = c.secondary)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OrbitActionButton(
                    text = "Crear fondo generativo en ORBIT Wallpapers (IA)",
                    icon = Icons.Default.Wallpaper,
                    onClick = onOpenWallpapersStudio,
                    accent = c.secondary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text("FONDOS INTEGRADOS", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "" to "Ninguno",
                        "img_atelier_four_colors" to "4 Colours Pop",
                        "img_atelier_frutiger_metro" to "Cielo Metro",
                        "img_atelier_lumen_synth" to "Neón Crepuscular",
                        "img_orbit_hero" to "Órbita Cósmica"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = g.wallpaperCustomUri.isBlank() && g.wallpaperImageResKey == key,
                            onClick = { viewModel.updateGlobal { it.copy(wallpaperCustomUri = "", wallpaperImageResKey = key, wallpaperOpacity = if (key.isBlank()) 0f else it.wallpaperOpacity.coerceAtLeast(0.45f)) } },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Opacidad del fondo", g.wallpaperOpacity, 0f..1f, "${(g.wallpaperOpacity * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(wallpaperOpacity = v) }
                }
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    LabeledFloatSlider("Desenfoque real del fondo", g.wallpaperBlurDp, 0f..24f, "${g.wallpaperBlurDp.roundToInt()} dp") { v ->
                        viewModel.updateGlobal { it.copy(wallpaperBlurDp = v) }
                    }
                } else Text("El desenfoque del fondo requiere Android 12 o superior.", style = MaterialTheme.typography.labelSmall)

                Text("PATRÓN DINÁMICO", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WallpaperPatternType.entries.forEach { pat ->
                        FilterChip(
                            selected = g.wallpaperPattern == pat,
                            onClick = { viewModel.updateGlobal { it.copy(wallpaperPattern = pat) } },
                            label = { Text(pat.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Intensidad del patrón", g.patternIntensity, 0f..1f, "${(g.patternIntensity * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(patternIntensity = v) }
                }
                Text("TEXTURA SUPERFICIAL", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SurfaceTextureOverlay.entries.forEach { tx ->
                        FilterChip(
                            selected = g.surfaceTexture == tx,
                            onClick = {
                                viewModel.updateGlobal {
                                    it.copy(
                                        surfaceTexture = tx,
                                        textureOverlay = tx != SurfaceTextureOverlay.NONE
                                    )
                                }
                            },
                            label = { Text(tx.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Intensidad de textura", g.textureIntensity, 0f..1f, "${(g.textureIntensity * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(textureIntensity = v) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Textura de líneas finas (CRT / Grano)", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = g.textureOverlay, onCheckedChange = { v -> viewModel.updateGlobal { it.copy(textureOverlay = v) } })
                }

                Spacer(Modifier.height(6.dp))
                LabeledFloatSlider("Densidad general", g.densityMultiplier, 0.65f..1.45f, "${(g.densityMultiplier * 100).roundToInt()}%") { v ->
                    viewModel.updateGlobal { it.copy(densityMultiplier = v) }
                }
                LabeledFloatSlider("Márgenes laterales", g.screenPaddingDp.toFloat(), 6f..28f, "${g.screenPaddingDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(screenPaddingDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Separación entre tarjetas", g.itemGapDp.toFloat(), 4f..24f, "${g.itemGapDp} dp") { v ->
                    viewModel.updateGlobal { it.copy(itemGapDp = v.roundToInt()) }
                }
            }
        }
    }
}

@Composable
private fun FontChoiceRow(selected: OrbitFontChoice, onSelect: (OrbitFontChoice) -> Unit) {
    val aes = LocalOrbitAesthetic.current
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OrbitFontChoice.entries.forEach { font ->
            FilterChip(
                selected = selected == font,
                onClick = { onSelect(font) },
                label = { Text(font.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                shape = aes.chipShape()
            )
        }
    }
}

@Composable
fun ThemesAndProfilesTab(
    activeProfile: OrbitThemeProfile,
    customProfiles: List<OrbitThemeProfile>,
    viewModel: OrbitCustomizationViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showSaveDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var targetPillarDialogProfile by remember { mutableStateOf<OrbitThemeProfile?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            OrbitPanel(accentColor = c.primary) {
                Text("Perfil activo: ${activeProfile.name}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Text(activeProfile.description, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OrbitActionButton(
                        text = "Guardar perfil",
                        icon = Icons.Default.Check,
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    OrbitActionButton(
                        text = "Nuevo desde cero",
                        icon = Icons.Default.Add,
                        onClick = { viewModel.createBlankProfile("Mi ORBIT ${customProfiles.size + 1}") },
                        accent = c.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(viewModel.exportActiveProfileJson()))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Copiar JSON")
                    }
                    TextButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "ORBIT Perfil: ${activeProfile.name}")
                                putExtra(Intent.EXTRA_TEXT, viewModel.exportActiveProfileJson())
                            }
                            context.startActivity(Intent.createChooser(share, "Compartir tema ORBIT"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Compartir")
                    }
                    TextButton(onClick = { showImportDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Importar")
                    }
                }
            }
        }

        item {
            Text("PERFILES INICIALES INCLUIDOS", style = MaterialTheme.typography.labelMedium, color = c.primary)
        }
        items(OrbitPresetProfiles.builtInProfiles, key = { it.id }) { prof ->
            ProfileCatalogCard(
                prof = prof,
                isActive = prof.id == activeProfile.id,
                canDelete = false,
                onApplyAll = { viewModel.applyFullProfile(prof) },
                onApplyPillar = { targetPillarDialogProfile = prof },
                onDuplicate = { viewModel.duplicateProfile(prof, "${prof.name} (Personalizado)") },
                onDelete = {}
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("TUS PERFILES GUARDADOS (${customProfiles.size})", style = MaterialTheme.typography.labelMedium, color = c.secondary)
        }
        if (customProfiles.isEmpty()) {
            item {
                OrbitPanel {
                    Text("Aún no has guardado perfiles propios. Configura cualquier detalle y pulsa 'Guardar perfil'.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
            }
        }
        items(customProfiles, key = { it.id }) { prof ->
            ProfileCatalogCard(
                prof = prof,
                isActive = prof.id == activeProfile.id,
                canDelete = true,
                onApplyAll = { viewModel.applyFullProfile(prof) },
                onApplyPillar = { targetPillarDialogProfile = prof },
                onDuplicate = { viewModel.duplicateProfile(prof, "${prof.name} (Copia)") },
                onDelete = { viewModel.deleteCustomProfile(prof.id) }
            )
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf(activeProfile.name) }
        var desc by remember { mutableStateOf(activeProfile.description) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Guardar perfil visual", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del perfil") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción") }, maxLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveCurrentAsProfile(name, desc); showSaveDialog = false }) {
                    Text("Guardar", color = c.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancelar", color = c.textSecondary) }
            }
        )
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Importar tema JSON", color = c.textPrimary) },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    placeholder = { Text("Pega aquí el JSON exportado de un perfil ORBIT...") },
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.importProfileJson(jsonInput); showImportDialog = false }) {
                    Text("Importar y aplicar", color = c.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancelar", color = c.textSecondary) }
            }
        )
    }

    targetPillarDialogProfile?.let { sourceProf ->
        AlertDialog(
            onDismissRequest = { targetPillarDialogProfile = null },
            containerColor = c.surfaceOpaque,
            title = { Text("Aplicar '${sourceProf.name}' a un solo pilar", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "intelligence" to "Intelligence",
                        "atelier" to "Atelier",
                        "music" to "Music (Player)",
                        "singulus" to "Singulus"
                    ).forEach { (key, title) ->
                        OrbitActionButton(
                            text = "Solo en $title",
                            onClick = {
                                viewModel.applyProfileToSinglePillar(sourceProf, key)
                                targetPillarDialogProfile = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { targetPillarDialogProfile = null }) { Text("Cerrar", color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun ProfileCatalogCard(
    prof: OrbitThemeProfile,
    isActive: Boolean,
    canDelete: Boolean,
    onApplyAll: () -> Unit,
    onApplyPillar: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    OrbitPanel(accentColor = if (isActive) c.primary else null) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(prof.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Text(prof.description, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(prof.global.background, prof.global.primary, prof.global.secondary).forEach { sw ->
                    Box(Modifier.size(14.dp).clip(CircleShape).background(sw).border(1.dp, c.border, CircleShape))
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = c.textSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OrbitActionButton(
                text = if (isActive) "Activo" else "Aplicar todo",
                enabled = !isActive,
                onClick = onApplyAll,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onApplyPillar) { Text("Solo 1 pilar", color = c.secondary) }
            TextButton(onClick = onDuplicate) { Text("Duplicar", color = c.primary) }
        }
    }
}
