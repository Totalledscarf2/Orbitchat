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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitPanel
import com.example.atelier.chipShape
import com.example.atelier.parseHexColor
import com.example.customization.ColorTokenRow
import com.example.customization.LabeledFloatSlider
import kotlin.math.roundToInt

@Composable
fun WallpaperElementEditorPanel(
    design: WallpaperDesignSchema,
    selectedElementId: String?,
    viewModel: OrbitWallpapersViewModel,
    accent: Color
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var showAddShapeMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        // 1. Global Atmosphere & Symmetry
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Fondo, Luz, Textura y Simetría", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                TextButton(onClick = { viewModel.shuffleColorsFromPalette() }) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Mezclar", color = accent)
                }
            }
            Spacer(Modifier.height(4.dp))

            Text("TIPO DE GRADIENTE", style = MaterialTheme.typography.labelSmall, color = accent)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WallpaperGradientType.entries.forEach { gt ->
                    FilterChip(
                        selected = design.background.gradientType == gt,
                        onClick = { viewModel.updateDesign { it.copy(background = it.background.copy(gradientType = gt)) } },
                        label = { Text(gt.label, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }

            design.background.colorsHex.forEachIndexed { idx, hex ->
                ColorTokenRow("Color de fondo #${idx + 1}", hex) { newHex ->
                    viewModel.updateDesign { d ->
                        val nextCols = d.background.colorsHex.toMutableList()
                        if (idx in nextCols.indices) nextCols[idx] = newHex
                        d.copy(background = d.background.copy(colorsHex = nextCols))
                    }
                }
            }
            LabeledFloatSlider("Ángulo del gradiente", design.background.angleDeg, 0f..360f, "${design.background.angleDeg.roundToInt()}°") { v ->
                viewModel.updateDesign { it.copy(background = it.background.copy(angleDeg = v)) }
            }
            LabeledFloatSlider("Intensidad de iluminación ambiental", design.background.lightingIntensity, 0f..1f, "${(design.background.lightingIntensity * 100).roundToInt()}%") { v ->
                viewModel.updateDesign { it.copy(background = it.background.copy(lightingIntensity = v)) }
            }
            ColorTokenRow("Color de iluminación / halo", design.background.lightingHex) { hex ->
                viewModel.updateDesign { it.copy(background = it.background.copy(lightingHex = hex)) }
            }

            Text("SIMETRÍA DE COMPOSICIÓN", style = MaterialTheme.typography.labelSmall, color = accent)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WallpaperSymmetryMode.entries.forEach { sym ->
                    FilterChip(
                        selected = design.symmetry == sym,
                        onClick = { viewModel.updateDesign { it.copy(symmetry = sym) } },
                        label = { Text(sym.label, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }
            LabeledFloatSlider("Escala / densidad de elementos", design.densityScale, 0.4f..1.6f, "${(design.densityScale * 100).roundToInt()}%") { v ->
                viewModel.updateDesign { it.copy(densityScale = v) }
            }

            Text("TEXTURA DE SUPERFICIE", style = MaterialTheme.typography.labelSmall, color = accent)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WallpaperTextureType.entries.forEach { tex ->
                    FilterChip(
                        selected = design.background.texture == tex,
                        onClick = { viewModel.updateDesign { it.copy(background = it.background.copy(texture = tex)) } },
                        label = { Text(tex.label, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }
            if (design.background.texture != WallpaperTextureType.NONE) {
                LabeledFloatSlider("Intensidad de textura", design.background.textureIntensity, 0.05f..1f, "${(design.background.textureIntensity * 100).roundToInt()}%") { v ->
                    viewModel.updateDesign { it.copy(background = it.background.copy(textureIntensity = v)) }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("SHADER ATMOSFÉRICO", style = MaterialTheme.typography.labelSmall, color = accent)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WallpaperShaderEffect.entries.forEach { se ->
                    FilterChip(
                        selected = design.background.shaderEffect == se,
                        onClick = { viewModel.updateDesign { it.copy(background = it.background.copy(shaderEffect = se)) } },
                        label = { Text(se.label, style = MaterialTheme.typography.labelSmall) },
                        shape = aes.chipShape()
                    )
                }
            }
            if (design.background.shaderEffect != WallpaperShaderEffect.NONE) {
                LabeledFloatSlider("Intensidad de shader", design.background.shaderIntensity, 0.08f..1f, "${(design.background.shaderIntensity * 100).roundToInt()}%") { v ->
                    viewModel.updateDesign { it.copy(background = it.background.copy(shaderIntensity = v)) }
                }
            }
        }

        // 2. Layers List + Add Shape
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Capas visuales (${design.elements.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                TextButton(onClick = { showAddShapeMenu = !showAddShapeMenu }) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Añadir forma", color = accent)
                }
            }
            if (showAddShapeMenu) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WallpaperElementType.entries.forEach { type ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.addElement(type)
                                showAddShapeMenu = false
                            },
                            label = { Text(type.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            if (design.elements.isEmpty()) {
                Text("Sin capas aún. Pulsa 'Añadir forma' o genera un diseño con IA.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            } else {
                design.elements.reversed().forEach { el ->
                    val isSelected = el.id == selectedElementId
                    val swatch = parseHexColor(el.fillHex, accent)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) accent.copy(alpha = 0.16f) else c.surfaceElevated.copy(alpha = 0.45f))
                            .border(1.dp, if (isSelected) accent else c.border, RoundedCornerShape(12.dp))
                            .clickable { viewModel.selectElement(if (isSelected) null else el.id) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(swatch).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(el.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            Text("${el.type.label} · ${(el.alpha * 100).roundToInt()}% opacidad", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        }
                        IconButton(onClick = { viewModel.moveElementLayer(el.id, 1) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Subir capa", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.moveElementLayer(el.id, -1) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar capa", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.updateElement(el.id) { it.copy(visible = !it.visible) } }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (el.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Visibilidad",
                                tint = if (el.visible) accent else c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { viewModel.duplicateElement(el.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicar", tint = c.textSecondary, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { viewModel.deleteElement(el.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 3. Selected Element Fine-Grained Inspector
        val selectedEl = design.elements.firstOrNull { it.id == selectedElementId }
        if (selectedEl != null) {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
                Text("Editando capa: ${selectedEl.name}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent)
                Spacer(Modifier.height(6.dp))
                if (selectedEl.type == WallpaperElementType.TEXT_LABEL) {
                    OutlinedTextField(
                        value = selectedEl.labelText,
                        onValueChange = { txt -> viewModel.updateElement(selectedEl.id) { it.copy(labelText = txt.take(28)) } },
                        label = { Text("Texto gráfico") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                }
                ColorTokenRow("Color principal de forma", selectedEl.fillHex) { hex ->
                    viewModel.updateElement(selectedEl.id) { it.copy(fillHex = hex) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Relleno con gradiente propio", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(
                        checked = selectedEl.useGradientFill,
                        onCheckedChange = { g -> viewModel.updateElement(selectedEl.id) { it.copy(useGradientFill = g) } }
                    )
                }
                if (selectedEl.useGradientFill) {
                    ColorTokenRow("Color final de gradiente", selectedEl.fillEndHex) { hex ->
                        viewModel.updateElement(selectedEl.id) { it.copy(fillEndHex = hex) }
                    }
                }
                ColorTokenRow("Color de borde / trazo", selectedEl.strokeHex) { hex ->
                    viewModel.updateElement(selectedEl.id) { it.copy(strokeHex = hex) }
                }
                LabeledFloatSlider("Posición horizontal (X)", selectedEl.x, 0f..1f, "${(selectedEl.x * 100).roundToInt()}%") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(x = v) }
                }
                LabeledFloatSlider("Posición vertical (Y)", selectedEl.y, 0f..1f, "${(selectedEl.y * 100).roundToInt()}%") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(y = v) }
                }
                LabeledFloatSlider("Anchura", selectedEl.width, 0.04f..1.4f, "${(selectedEl.width * 100).roundToInt()}%") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(width = v) }
                }
                LabeledFloatSlider("Altura", selectedEl.height, 0.04f..1.4f, "${(selectedEl.height * 100).roundToInt()}%") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(height = v) }
                }
                LabeledFloatSlider("Rotación", selectedEl.rotationDeg, -180f..180f, "${selectedEl.rotationDeg.roundToInt()}°") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(rotationDeg = v) }
                }
                LabeledFloatSlider("Opacidad", selectedEl.alpha, 0.05f..1f, "${(selectedEl.alpha * 100).roundToInt()}%") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(alpha = v) }
                }
                LabeledFloatSlider("Halo / brillo (glow)", selectedEl.glowRadiusFraction, 0f..0.16f, "${(selectedEl.glowRadiusFraction * 1000).roundToInt()}") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(glowRadiusFraction = v) }
                }
                LabeledFloatSlider("Grosor de trazo", selectedEl.strokeWidthFraction, 0f..0.03f, "${(selectedEl.strokeWidthFraction * 1000).roundToInt()}") { v ->
                    viewModel.updateElement(selectedEl.id) { it.copy(strokeWidthFraction = v) }
                }
                if (selectedEl.type == WallpaperElementType.POLYGON ||
                    selectedEl.type == WallpaperElementType.STAR ||
                    selectedEl.type == WallpaperElementType.CONCENTRIC_RINGS ||
                    selectedEl.type == WallpaperElementType.GRID_LINES ||
                    selectedEl.type == WallpaperElementType.RADIAL_BURST ||
                    selectedEl.type == WallpaperElementType.ZIGZAG_RIBBON ||
                    selectedEl.type == WallpaperElementType.CHECKER_CLUSTER ||
                    selectedEl.type == WallpaperElementType.ARCH_PORTAL
                ) {
                    LabeledFloatSlider("Lados / puntas / divisiones", selectedEl.pointsCount.toFloat(), 3f..16f, "${selectedEl.pointsCount}") { v ->
                        viewModel.updateElement(selectedEl.id) { it.copy(pointsCount = v.roundToInt()) }
                    }
                }
            }
        }
    }
}

@Composable
fun SvgCodeInspectorDialog(
    design: WallpaperDesignSchema,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    val clipboard = LocalClipboardManager.current
    var showSchemaJson by remember { mutableStateOf(false) }
    val codeText = remember(design, showSchemaJson) {
        if (showSchemaJson) design.toJsonString() else toSvgString(design)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Column {
                Text(if (showSchemaJson) "Esquema visual JSON" else "Código SVG generado", color = c.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showSchemaJson, onClick = { showSchemaJson = false }, label = { Text("SVG") })
                    FilterChip(selected = showSchemaJson, onClick = { showSchemaJson = true }, label = { Text("JSON") })
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.background)
                    .padding(10.dp)
            ) {
                Text(codeText, style = MaterialTheme.typography.labelSmall, color = c.primary)
            }
        },
        confirmButton = {
            TextButton(onClick = { clipboard.setText(AnnotatedString(codeText)) }) {
                Text("Copiar código", color = c.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = c.textSecondary) }
        }
    )
}

@Composable
fun VersionHistoryDialog(
    versions: List<WallpaperDesignSchema>,
    onRestore: (WallpaperDesignSchema) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = c.primary)
                Text("Historial de versiones (${versions.size})", color = c.textPrimary)
            }
        },
        text = {
            if (versions.isEmpty()) {
                Text("Aún no hay versiones anteriores en esta sesión. Cada generación o variación guarda la versión previa automáticamente.", color = c.textSecondary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    versions.forEachIndexed { idx, ver ->
                        OrbitActionButton(
                            text = "#${idx + 1}: ${ver.title} (${ver.elements.size} capas)",
                            icon = Icons.Default.Palette,
                            onClick = {
                                onRestore(ver)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = c.textSecondary) }
        }
    )
}
