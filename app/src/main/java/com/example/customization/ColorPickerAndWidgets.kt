package com.example.customization

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitPanel
import com.example.atelier.cardShape
import com.example.atelier.parseHexColor
import kotlin.math.roundToInt

fun colorToHexString(color: Color): String {
    val argb = color.toArgb()
    return String.format("#%06X", argb and 0xFFFFFF)
}

@Composable
fun OrbitColorPickerDialog(
    title: String,
    initialHex: String,
    onSelectHex: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialColor = remember(initialHex) { parseHexColor(initialHex, Color(0xFF5CC8FF)) }
    val initArgb = initialColor.toArgb()
    var r by remember { mutableIntStateOf((initArgb shr 16) and 0xFF) }
    var g by remember { mutableIntStateOf((initArgb shr 8) and 0xFF) }
    var b by remember { mutableIntStateOf(initArgb and 0xFF) }
    var hexInput by remember { mutableStateOf(colorToHexString(initialColor)) }

    val currentColor = Color(r / 255f, g / 255f, b / 255f, 1f)
    val c = LocalOrbitAesthetic.current.colors

    val quickSwatches = listOf(
        "#5CC8FF", "#00E5FF", "#6B7CFF", "#A78BFA", "#FF2E93", "#FF3B00",
        "#A3FF12", "#34D399", "#FACC15", "#FFFFFF", "#F3EFE6", "#080E24", "#05030A", "#111827"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(currentColor)
                            .border(1.5.dp, c.border, RoundedCornerShape(14.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase().take(7)
                            hexInput = cleaned
                            if (Regex("^#[0-9A-F]{6}$").matches(cleaned)) {
                                val parsed = parseHexColor(cleaned, currentColor).toArgb()
                                r = (parsed shr 16) and 0xFF
                                g = (parsed shr 8) and 0xFF
                                b = parsed and 0xFF
                            }
                        },
                        label = { Text("HEX (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // RGB Sliders
                RgbChannelSlider("R", r, Color(0xFFEF4444)) { newR ->
                    r = newR
                    hexInput = String.format("#%02X%02X%02X", newR, g, b)
                }
                RgbChannelSlider("G", g, Color(0xFF22C55E)) { newG ->
                    g = newG
                    hexInput = String.format("#%02X%02X%02X", r, newG, b)
                }
                RgbChannelSlider("B", b, Color(0xFF3B82F6)) { newB ->
                    b = newB
                    hexInput = String.format("#%02X%02X%02X", r, g, newB)
                }

                Text("Muestras rápidas", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickSwatches.forEach { hex ->
                        val sw = parseHexColor(hex, Color.Cyan)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(sw)
                                .border(1.5.dp, if (hex.equals(hexInput, true)) c.primary else c.border, CircleShape)
                                .clickable {
                                    val argb = sw.toArgb()
                                    r = (argb shr 16) and 0xFF
                                    g = (argb shr 8) and 0xFF
                                    b = argb and 0xFF
                                    hexInput = hex
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val finalHex = String.format("#%02X%02X%02X", r, g, b)
                onSelectHex(finalHex)
                onDismiss()
            }) {
                Text("Aplicar color", color = c.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = c.textSecondary)
            }
        }
    )
}

@Composable
private fun RgbChannelSlider(
    channel: String,
    value: Int,
    trackColor: Color,
    onChange: (Int) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$channel: ${value.toString().padStart(3, '0')}",
            style = MaterialTheme.typography.labelMedium,
            color = c.textPrimary,
            modifier = Modifier.width(48.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = trackColor, activeTrackColor = trackColor),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ColorTokenRow(
    label: String,
    hex: String,
    onSelected: (String) -> Unit
) = ColorTokenRow(label, hex, null, onSelected)

@Composable
fun ColorTokenRow(
    label: String,
    hex: String,
    resetHex: String?,
    onSelected: (String) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    var showPicker by remember { mutableStateOf(false) }
    val swatch = remember(hex) { parseHexColor(hex, c.primary) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { showPicker = true }
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (resetHex != null && !hex.equals(resetHex, ignoreCase = true)) {
                androidx.compose.material3.TextButton(onClick = { onSelected(resetHex) }) { Text("Restablecer", style = MaterialTheme.typography.labelSmall) }
            }
            Text(hex.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.5.dp, c.border, CircleShape)
            )
        }
    }

    if (showPicker) {
        OrbitColorPickerDialog(
            title = label,
            initialHex = hex,
            onSelectHex = onSelected,
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
fun GradientEditorSection(
    title: String,
    spec: GradientSpec,
    onUpdate: (GradientSpec) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Switch(checked = spec.enabled, onCheckedChange = { onUpdate(spec.copy(enabled = it)) })
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, c.border, RoundedCornerShape(10.dp))
        ) {
            drawRect(angledLinearBrush(spec, size.width, size.height, spec.startColor, spec.endColor))
        }

        if (spec.enabled) {
            ColorTokenRow("Inicio del gradiente", spec.startHex) { onUpdate(spec.copy(startHex = it)) }
            ColorTokenRow("Fin del gradiente", spec.endHex) { onUpdate(spec.copy(endHex = it)) }
            LabeledFloatSlider("Ángulo", spec.angleDegrees, 0f..360f, "${spec.angleDegrees.roundToInt()}°") {
                onUpdate(spec.copy(angleDegrees = it))
            }
            LabeledFloatSlider("Intensidad", spec.intensity, 0.1f..1f, "${(spec.intensity * 100).roundToInt()}%") {
                onUpdate(spec.copy(intensity = it))
            }
            LabeledFloatSlider("Transparencia", spec.alpha, 0.15f..1f, "${(spec.alpha * 100).roundToInt()}%") {
                onUpdate(spec.copy(alpha = it))
            }
        }
    }
}

@Composable
fun LabeledFloatSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueDisplay: String,
    onValueChange: (Float) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            Text(valueDisplay, style = MaterialTheme.typography.labelMedium, color = c.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
fun CollapsibleConfigCard(
    title: String,
    subtitle: String,
    initiallyExpanded: Boolean = false,
    onReset: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    OrbitPanel(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
            if (onReset != null) {
                IconButton(onClick = onReset) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Restablecer $title", tint = c.secondary)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Contraer" else "Expandir",
                tint = c.primary
            )
        }
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.border.copy(alpha = 0.45f))
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun LiveOrbitPreviewCard(
    profile: OrbitThemeProfile,
    focusedOverride: PillarOverrideConfig? = null,
    modifier: Modifier = Modifier
) {
    val eff = profile.resolveEffectiveGlobal(focusedOverride)
    val pkg = profile.toAestheticPackage(focusedOverride)
    val shape = pkg.cardShape()
    val cornerBtn = RoundedCornerShape(eff.buttonCornerDp.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BorderStroke(eff.borderWidthDp.dp.coerceAtLeast(0.8.dp), eff.border), shape)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRect(angledLinearBrush(eff.backgroundGradient, size.width, size.height, eff.background, eff.backgroundSecondary))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding((12f * eff.densityMultiplier).coerceIn(8f, 20f).dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (focusedOverride?.useIndependentTheme == true) "VISTA PREVIA DEL PILAR" else "VISTA PREVIA EN TIEMPO REAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = eff.primary
                )
                Text(
                    text = "${eff.materialType.label} · ${eff.iconStyle.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = eff.textSecondary
                )
            }
            Surface(
                shape = shape,
                color = eff.surface,
                border = BorderStroke(eff.borderWidthDp.dp, eff.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(eff.chipCornerDp.dp))
                            .background(Brush.linearGradient(listOf(eff.primary, eff.secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = resolveOrbitIcon("auto_awesome", eff.iconStyle),
                            contentDescription = null,
                            tint = eff.onPrimary,
                            modifier = Modifier.size(eff.iconSizeDp.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (eff.uppercaseHeaders) profile.home.logoText.uppercase() else profile.home.logoText,
                            style = MaterialTheme.typography.titleMedium,
                            color = eff.textPrimary
                        )
                        Text(
                            text = "Tipografía ${eff.displayFont.name.replace("_", " ")} · Radio ${eff.cardCornerDp}dp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = eff.textSecondary
                        )
                    }
                    Button(
                        onClick = {},
                        shape = cornerBtn,
                        colors = ButtonDefaults.buttonColors(containerColor = eff.primary, contentColor = eff.onPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Botón", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
