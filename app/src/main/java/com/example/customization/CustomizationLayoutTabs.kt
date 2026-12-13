package com.example.customization

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitPanel
import com.example.atelier.chipShape
import kotlin.math.roundToInt

@Composable
fun DesktopAndNavTab(
    profile: OrbitThemeProfile,
    viewModel: OrbitCustomizationViewModel,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val nav = profile.nav
    val search = profile.search
    val home = profile.home

    var showAddWidgetDialog by remember { mutableStateOf(false) }
    var iconPickerTargetNavRoute by remember { mutableStateOf<String?>(null) }
    var iconPickerTargetPillarRoute by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            CollapsibleConfigCard(
                title = "1. Logotipo y Posición ORBIT",
                subtitle = "Posición del emblema, texto personalizado y lema",
                initiallyExpanded = true,
                onReset = { viewModel.resetHomeDesktop() }
            ) {
                Text("POSICIÓN DEL LOGOTIPO", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LogoPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = home.logoPosition == pos,
                            onClick = { viewModel.updateHome { it.copy(logoPosition = pos) } },
                            label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = home.logoText,
                    onValueChange = { v -> viewModel.updateHome { it.copy(logoText = v.take(20)) } },
                    label = { Text("Texto del logotipo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mostrar lema en Home", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = home.showTagline, onCheckedChange = { v -> viewModel.updateHome { it.copy(showTagline = v) } })
                }
                if (home.showTagline) {
                    OutlinedTextField(
                        value = home.taglineText,
                        onValueChange = { v -> viewModel.updateHome { it.copy(taglineText = v.take(120)) } },
                        label = { Text("Subtítulo / lema") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "2. Barra de Navegación",
                subtitle = "Posición (izq/der/arriba/abajo), anchura, orden e iconos",
                onReset = { viewModel.resetNavigation() }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Barra visible", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = nav.visible, onCheckedChange = { v -> viewModel.updateNav { it.copy(visible = v) } })
                }
                Text("UBICACIÓN EN PANTALLA", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NavPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = nav.position == pos,
                            onClick = { viewModel.updateNav { it.copy(position = pos) } },
                            label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Anchura lateral", nav.widthDp.toFloat(), 50f..92f, "${nav.widthDp} dp") { v ->
                    viewModel.updateNav { it.copy(widthDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Transparencia de barra", nav.alpha, 0.3f..1f, "${(nav.alpha * 100).roundToInt()}%") { v ->
                    viewModel.updateNav { it.copy(alpha = v) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mostrar etiquetas de texto", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Switch(checked = nav.showLabels, onCheckedChange = { v -> viewModel.updateNav { it.copy(showLabels = v) } })
                }

                Spacer(Modifier.height(6.dp))
                Text("ORDEN, ICONOS Y VISIBILIDAD", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Spacer(Modifier.height(4.dp))
                nav.itemOrder.forEachIndexed { idx, route ->
                    val hidden = route in nav.hiddenItems
                    val iconKey = nav.iconOverrides[route] ?: when (route) {
                        "home" -> "home"
                        "intelligence" -> "auto_awesome"
                        "atelier" -> "palette"
                        "wallpapers" -> "wallpaper"
                        "music" -> "library_music"
                        "radio" -> "radio"
                        "singulus" -> "face"
                        "customization" -> "tune"
                        else -> "person"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceElevated.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = { iconPickerTargetNavRoute = route }, modifier = Modifier.size(34.dp)) {
                            Icon(resolveOrbitIcon(iconKey, profile.global.iconStyle), contentDescription = "Cambiar icono $route", tint = c.primary)
                        }
                        Text(route.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.moveNavItem(idx, (idx - 1).coerceAtLeast(0)) }, enabled = idx > 0, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { viewModel.moveNavItem(idx, (idx + 1).coerceAtMost(nav.itemOrder.lastIndex)) }, enabled = idx < nav.itemOrder.lastIndex, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                if (route != "customization") {
                                    val next = if (hidden) nav.hiddenItems - route else nav.hiddenItems + route
                                    viewModel.updateNav { it.copy(hiddenItems = next) }
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Visibilidad",
                                tint = if (hidden) c.textSecondary else c.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "3. Barra de Búsqueda",
                subtitle = "Apariencia, dimensiones, texto y acción predeterminada"
            ) {
                Text("APARIENCIA DE BÚSQUEDA", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SearchBarStyle.entries.forEach { st ->
                        FilterChip(
                            selected = search.style == st,
                            onClick = { viewModel.updateSearch { it.copy(style = st) } },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Altura", search.heightDp.toFloat(), 40f..64f, "${search.heightDp} dp") { v ->
                    viewModel.updateSearch { it.copy(heightDp = v.roundToInt()) }
                }
                LabeledFloatSlider("Redondeo", search.cornerDp.toFloat(), 0f..50f, "${search.cornerDp} dp") { v ->
                    viewModel.updateSearch { it.copy(cornerDp = v.roundToInt()) }
                }
                OutlinedTextField(
                    value = search.placeholderText,
                    onValueChange = { v -> viewModel.updateSearch { it.copy(placeholderText = v.take(60)) } },
                    label = { Text("Texto guía (placeholder)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text("COMPORTAMIENTO AL ENVIAR", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SMART_ROUTE" to "Ruteo inteligente", "INTELLIGENCE" to "Siempre IA", "TAVILY_BUSCA" to "Siempre @busca").forEach { (k, label) ->
                        FilterChip(
                            selected = search.behavior == k,
                            onClick = { viewModel.updateSearch { it.copy(behavior = k) } },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "4. Widgets del Escritorio (Drag & Drop)",
                subtitle = "Arrastra para reordenar, cambia ancho, alto, colores o añade widgets",
                initiallyExpanded = true
            ) {
                Text("DISTRIBUCIÓN GENERAL", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HomeLayoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = home.layoutMode == mode,
                            onClick = { viewModel.updateHome { it.copy(layoutMode = mode) } },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            shape = aes.chipShape()
                        )
                    }
                }
                LabeledFloatSlider("Columnas de tarjetas de pilares", home.pillarColumns.toFloat(), 1f..4f, "${home.pillarColumns} col") { v ->
                    viewModel.updateHome { it.copy(pillarColumns = v.roundToInt()) }
                }

                Spacer(Modifier.height(6.dp))
                OrbitActionButton(
                    text = "Añadir widget al escritorio",
                    icon = Icons.Default.Add,
                    onClick = { showAddWidgetDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                home.widgets.forEachIndexed { idx, w ->
                    DraggableWidgetConfigRow(
                        index = idx,
                        total = home.widgets.size,
                        widget = w,
                        onMove = { from, to -> viewModel.moveHomeWidget(from, to) },
                        onUpdate = { updated ->
                            viewModel.updateHome { h -> h.copy(widgets = h.widgets.map { if (it.id == w.id) updated else it }) }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        item {
            CollapsibleConfigCard(
                title = "5. Tarjetas de los 4 Pilares en Inicio",
                subtitle = "Colores, títulos, subtítulos, iconos y visibilidad individual"
            ) {
                home.pillarCards.forEach { card ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = { iconPickerTargetPillarRoute = card.route }, modifier = Modifier.size(34.dp)) {
                                    Icon(resolveOrbitIcon(card.iconKey, profile.global.iconStyle), contentDescription = "Icono", tint = c.primary)
                                }
                                Text(card.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            }
                            Switch(
                                checked = card.visible,
                                onCheckedChange = { vis ->
                                    viewModel.updateHome { h ->
                                        h.copy(pillarCards = h.pillarCards.map { if (it.route == card.route) it.copy(visible = vis) else it })
                                    }
                                }
                            )
                        }
                        OutlinedTextField(
                            value = card.title,
                            onValueChange = { v ->
                                viewModel.updateHome { h ->
                                    h.copy(pillarCards = h.pillarCards.map { if (it.route == card.route) it.copy(title = v.take(24)) else it })
                                }
                            },
                            label = { Text("Título") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = card.subtitle,
                            onValueChange = { v ->
                                viewModel.updateHome { h ->
                                    h.copy(pillarCards = h.pillarCards.map { if (it.route == card.route) it.copy(subtitle = v.take(48)) else it })
                                }
                            },
                            label = { Text("Subtítulo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ColorTokenRow("Color inicio tarjeta", card.bgStartHex) { hex ->
                            viewModel.updateHome { h ->
                                h.copy(pillarCards = h.pillarCards.map { if (it.route == card.route) it.copy(bgStartHex = hex) else it })
                            }
                        }
                        ColorTokenRow("Color fin tarjeta", card.bgEndHex) { hex ->
                            viewModel.updateHome { h ->
                                h.copy(pillarCards = h.pillarCards.map { if (it.route == card.route) it.copy(bgEndHex = hex) else it })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddWidgetDialog) {
        AlertDialog(
            onDismissRequest = { showAddWidgetDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Añadir widget a Inicio", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HomeWidgetType.entries.forEach { wt ->
                        OrbitActionButton(
                            text = wt.defaultTitle,
                            onClick = { viewModel.addWidget(wt); showAddWidgetDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAddWidgetDialog = false }) { Text("Cerrar", color = c.textSecondary) } }
        )
    }

    iconPickerTargetNavRoute?.let { targetRoute ->
        IconChoiceDialog(
            title = "Elegir icono para $targetRoute",
            iconStyle = profile.global.iconStyle,
            onPick = { iconKey ->
                viewModel.updateNav { it.copy(iconOverrides = it.iconOverrides + (targetRoute to iconKey)) }
                iconPickerTargetNavRoute = null
            },
            onDismiss = { iconPickerTargetNavRoute = null }
        )
    }

    iconPickerTargetPillarRoute?.let { targetPillar ->
        IconChoiceDialog(
            title = "Elegir icono de tarjeta",
            iconStyle = profile.global.iconStyle,
            onPick = { iconKey ->
                viewModel.updateHome { h ->
                    h.copy(pillarCards = h.pillarCards.map { if (it.route == targetPillar) it.copy(iconKey = iconKey) else it })
                }
                iconPickerTargetPillarRoute = null
            },
            onDismiss = { iconPickerTargetPillarRoute = null }
        )
    }
}

@Composable
private fun DraggableWidgetConfigRow(
    index: Int,
    total: Int,
    widget: HomeWidgetConfig,
    onMove: (Int, Int) -> Unit,
    onUpdate: (HomeWidgetConfig) -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surfaceElevated.copy(alpha = 0.55f))
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = "Arrastrar widget",
                tint = c.primary,
                modifier = Modifier
                    .size(28.dp)
                    .pointerInput(index, total) {
                        detectVerticalDragGestures(
                            onDragEnd = { dragAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragAccum += dragAmount
                                if (dragAccum > 70f && index < total - 1) {
                                    onMove(index, index + 1)
                                    dragAccum = 0f
                                } else if (dragAccum < -70f && index > 0) {
                                    onMove(index, index - 1)
                                    dragAccum = 0f
                                }
                            }
                        )
                    }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(widget.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text("${widget.type.defaultTitle} · ${if (widget.sizeSpan == 2) "Ancho completo" else "1/2 ancho"}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
            IconButton(onClick = { onMove(index, (index - 1).coerceAtLeast(0)) }, enabled = index > 0, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = c.textSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { onMove(index, (index + 1).coerceAtMost(total - 1)) }, enabled = index < total - 1, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", tint = c.textSecondary, modifier = Modifier.size(16.dp))
            }
            Switch(checked = widget.visible, onCheckedChange = { onUpdate(widget.copy(visible = it)) })
        }
        if (widget.visible) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = widget.sizeSpan == 1,
                    onClick = { onUpdate(widget.copy(sizeSpan = 1)) },
                    label = { Text("Compacto (1/2)", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = widget.sizeSpan == 2,
                    onClick = { onUpdate(widget.copy(sizeSpan = 2)) },
                    label = { Text("Ancho completo", style = MaterialTheme.typography.labelSmall) }
                )
            }
            LabeledFloatSlider("Altura sugerida", widget.heightDp.toFloat(), 84f..300f, "${widget.heightDp} dp") { v ->
                onUpdate(widget.copy(heightDp = v.roundToInt()))
            }
            ColorTokenRow("Fondo personalizado widget (opcional)", widget.customBgHex.ifBlank { "#1A2C58" }) { hex ->
                onUpdate(widget.copy(customBgHex = hex))
            }
            if (widget.customBgHex.isNotBlank()) {
                TextButton(onClick = { onUpdate(widget.copy(customBgHex = "")) }) {
                    Text("Quitar color propio del widget", color = c.secondary)
                }
            }
        }
    }
}

@Composable
private fun IconChoiceDialog(
    title: String,
    iconStyle: OrbitIconStyle,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = { Text(title, color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ALL_ICON_CHOICES.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { (key, label) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surfaceElevated)
                                    .clickable { onPick(key) }
                                    .padding(8.dp)
                            ) {
                                Icon(resolveOrbitIcon(key, iconStyle), contentDescription = label, tint = c.primary)
                                Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = c.textSecondary) } }
    )
}

@Composable
fun PillarsCustomizationTab(
    profile: OrbitThemeProfile,
    customProfiles: List<OrbitThemeProfile>,
    viewModel: OrbitCustomizationViewModel,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var selectedPillar by remember { mutableStateOf("intelligence") }

    val currentOverride = when (selectedPillar) {
        "intelligence" -> profile.intelligence.override
        "atelier" -> profile.atelier.override
        "music" -> profile.music.override
        else -> profile.singulus.override
    }

    fun updateCurrentOverride(transform: (PillarOverrideConfig) -> PillarOverrideConfig) {
        viewModel.updateActiveProfile { p ->
            when (selectedPillar) {
                "intelligence" -> p.copy(intelligence = p.intelligence.copy(override = transform(p.intelligence.override)))
                "atelier" -> p.copy(atelier = p.atelier.copy(override = transform(p.atelier.override)))
                "music" -> p.copy(music = p.music.copy(override = transform(p.music.override)))
                else -> p.copy(singulus = p.singulus.copy(override = transform(p.singulus.override)))
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "intelligence" to "Intelligence",
                    "atelier" to "Atelier",
                    "music" to "Music / Player",
                    "singulus" to "Singulus"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedPillar == key,
                        onClick = { selectedPillar = key },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        shape = aes.chipShape()
                    )
                }
            }
        }

        item {
            LiveOrbitPreviewCard(profile = profile, focusedOverride = currentOverride)
        }

        item {
            OrbitPanel(accentColor = c.primary) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Estética independiente para este pilar", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Text("Si se activa, este pilar ignora los colores y material globales.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    Switch(
                        checked = currentOverride.useIndependentTheme,
                        onCheckedChange = { enabled -> updateCurrentOverride { it.copy(useIndependentTheme = enabled) } }
                    )
                }

                if (currentOverride.useIndependentTheme) {
                    Spacer(Modifier.height(8.dp))
                    ColorTokenRow("Color principal del pilar", currentOverride.customPrimaryHex) { hex ->
                        updateCurrentOverride { it.copy(customPrimaryHex = hex) }
                    }
                    ColorTokenRow("Fondo propio del pilar", currentOverride.customBgHex) { hex ->
                        updateCurrentOverride { it.copy(customBgHex = hex) }
                    }
                    ColorTokenRow("Superficie de tarjetas", currentOverride.customSurfaceHex) { hex ->
                        updateCurrentOverride { it.copy(customSurfaceHex = hex) }
                    }
                    ColorTokenRow("Texto principal", currentOverride.customTextHex) { hex ->
                        updateCurrentOverride { it.copy(customTextHex = hex) }
                    }

                    Text("MATERIAL DEL PILAR", style = MaterialTheme.typography.labelSmall, color = c.primary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = currentOverride.materialOverride == null,
                            onClick = { updateCurrentOverride { it.copy(materialOverride = null) } },
                            label = { Text("Heredado", style = MaterialTheme.typography.labelSmall) }
                        )
                        VisualMaterialType.entries.forEach { mat ->
                            FilterChip(
                                selected = currentOverride.materialOverride == mat,
                                onClick = { updateCurrentOverride { it.copy(materialOverride = mat) } },
                                label = { Text(mat.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    val cornerVal = (currentOverride.cornerDpOverride ?: profile.global.cardCornerDp).toFloat()
                    LabeledFloatSlider("Redondeo exclusivo del pilar", cornerVal, 0f..36f, "${cornerVal.roundToInt()} dp") { v ->
                        updateCurrentOverride { it.copy(cornerDpOverride = v.roundToInt()) }
                    }

                    Text("APLICAR UN PERFIL SOLO A ESTE PILAR", style = MaterialTheme.typography.labelSmall, color = c.secondary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (OrbitPresetProfiles.builtInProfiles + customProfiles).forEach { prof ->
                            FilterChip(
                                selected = currentOverride.appliedProfileId == prof.name,
                                onClick = { viewModel.applyProfileToSinglePillar(prof, selectedPillar) },
                                label = { Text(prof.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        item {
            OrbitPanel {
                when (selectedPillar) {
                    "intelligence" -> {
                        val s = profile.intelligence
                        Text("Opciones propias de Intelligence", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("ESTILO DE CONVERSACIÓN", style = MaterialTheme.typography.labelSmall, color = c.primary)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("BUBBLES" to "Burbujas", "TERMINAL" to "Terminal técnico", "EDITORIAL" to "Editorial").forEach { (k, l) ->
                                FilterChip(
                                    selected = s.chatLayout == k,
                                    onClick = { viewModel.updateActiveProfile { it.copy(intelligence = s.copy(chatLayout = k)) } },
                                    label = { Text(l, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        ToggleRow("Mostrar indicador de tokens", s.showTokenBadge) { v ->
                            viewModel.updateActiveProfile { it.copy(intelligence = s.copy(showTokenBadge = v)) }
                        }
                        ToggleRow("Mostrar métricas y costos", s.showCostMetrics) { v ->
                            viewModel.updateActiveProfile { it.copy(intelligence = s.copy(showCostMetrics = v)) }
                        }
                        ToggleRow("Mostrar capacidades de visión", s.showModelCapabilities) { v ->
                            viewModel.updateActiveProfile { it.copy(intelligence = s.copy(showModelCapabilities = v)) }
                        }
                    }

                    "atelier" -> {
                        val s = profile.atelier
                        Text("Opciones propias de Atelier", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("DISTRIBUCIÓN DEL CATÁLOGO", style = MaterialTheme.typography.labelSmall, color = c.primary)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("CARDS" to "Tarjetas", "COMPACT_GRID" to "Compacto", "MAGAZINE" to "Revista").forEach { (k, l) ->
                                FilterChip(
                                    selected = s.catalogLayout == k,
                                    onClick = { viewModel.updateActiveProfile { it.copy(atelier = s.copy(catalogLayout = k)) } },
                                    label = { Text(l, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        ToggleRow("Mostrar fuentes y época histórica", s.showHistorySources) { v ->
                            viewModel.updateActiveProfile { it.copy(atelier = s.copy(showHistorySources = v)) }
                        }
                        ToggleRow("Mostrar acciones rápidas (Preview/Instalar)", s.showQuickTools) { v ->
                            viewModel.updateActiveProfile { it.copy(atelier = s.copy(showQuickTools = v)) }
                        }
                    }

                    "music" -> {
                        val s = profile.music
                        Text("Personalización de Music y Player", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("DISEÑO DEL REPRODUCTOR", style = MaterialTheme.typography.labelSmall, color = c.primary)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("COSMIC_CARD" to "Tarjeta cósmica", "VINYL_ORBIT" to "Vinilo circular", "STUDIO_DECK" to "Consola estudio", "MINIMAL_BAR" to "Minimalista").forEach { (k, l) ->
                                FilterChip(
                                    selected = s.playerLayout == k,
                                    onClick = { viewModel.updateActiveProfile { it.copy(music = s.copy(playerLayout = k)) } },
                                    label = { Text(l, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Text("BOTONES DE CONTROL", style = MaterialTheme.typography.labelSmall, color = c.primary)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("FILLED_CIRCLE" to "Círculo sólido", "GLASS_PILL" to "Cristal", "OUTLINE_SHARP" to "Borde recto").forEach { (k, l) ->
                                FilterChip(
                                    selected = s.controlButtonStyle == k,
                                    onClick = { viewModel.updateActiveProfile { it.copy(music = s.copy(controlButtonStyle = k)) } },
                                    label = { Text(l, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        LabeledFloatSlider("Tamaño de carátula", s.coverSizeDp.toFloat(), 40f..110f, "${s.coverSizeDp} dp") { v ->
                            viewModel.updateActiveProfile { it.copy(music = s.copy(coverSizeDp = v.roundToInt())) }
                        }
                        LabeledFloatSlider("Redondeo de carátula", s.coverCornerDp.toFloat(), 0f..64f, "${s.coverCornerDp} dp") { v ->
                            viewModel.updateActiveProfile { it.copy(music = s.copy(coverCornerDp = v.roundToInt())) }
                        }
                        ToggleRow("Visualizador de ondas", s.showVisualizer) { v ->
                            viewModel.updateActiveProfile { it.copy(music = s.copy(showVisualizer = v)) }
                        }
                        ToggleRow("Barra de progreso y tiempos", s.showProgressBar) { v ->
                            viewModel.updateActiveProfile { it.copy(music = s.copy(showProgressBar = v)) }
                        }
                        ToggleRow("Controles Shuffle / Repeat", s.showShuffleRepeat) { v ->
                            viewModel.updateActiveProfile { it.copy(music = s.copy(showShuffleRepeat = v)) }
                        }
                        ToggleRow("Indicador de dispositivo activo", s.showDeviceBadge) { v ->
                            viewModel.updateActiveProfile { it.copy(music = s.copy(showDeviceBadge = v)) }
                        }
                    }

                    else -> {
                        val s = profile.singulus
                        Text("Opciones propias de Singulus", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("GALERÍA DE IDENTIDADES", style = MaterialTheme.typography.labelSmall, color = c.primary)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("LIST" to "Lista detallada", "GRID" to "Tarjetas", "SPOTLIGHT" to "Retrato amplio").forEach { (k, l) ->
                                FilterChip(
                                    selected = s.galleryLayout == k,
                                    onClick = { viewModel.updateActiveProfile { it.copy(singulus = s.copy(galleryLayout = k)) } },
                                    label = { Text(l, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        LabeledFloatSlider("Redondeo de retratos", s.portraitCornerDp.toFloat(), 0f..64f, "${s.portraitCornerDp} dp") { v ->
                            viewModel.updateActiveProfile { it.copy(singulus = s.copy(portraitCornerDp = v.roundToInt())) }
                        }
                        ToggleRow("Mostrar rasgos y arquetipo", s.showPersonalityTags) { v ->
                            viewModel.updateActiveProfile { it.copy(singulus = s.copy(showPersonalityTags = v)) }
                        }
                        ToggleRow("Mostrar contador de recuerdos aislados", s.showMemoryCount) { v ->
                            viewModel.updateActiveProfile { it.copy(singulus = s.copy(showMemoryCount = v)) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { viewModel.resetPillar(selectedPillar) }) {
                    Text("Restablecer configuración de ${selectedPillar.uppercase()}", color = c.secondary)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalOrbitAesthetic.current.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
