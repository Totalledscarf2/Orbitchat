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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
import com.example.atelier.OrbitPanel
import com.example.atelier.parseHexColor
import com.example.customization.OrbitColorPickerDialog

@Composable
fun PosterBriefComposerTab(
    brief: PosterBrief,
    allAesthetics: List<AestheticPackage>,
    isLoading: Boolean,
    accent: Color,
    onUpdateBrief: ((PosterBrief) -> PosterBrief) -> Unit,
    onToggleAesthetic: (AestheticPackage) -> Unit,
    onUpdateWeight: (String, Float) -> Unit,
    onParseFreeform: (String) -> Unit,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier,
    loadModels: suspend () -> List<com.example.core.network.AiModelDescriptor> = { emptyList() }
) {
    val c = LocalOrbitAesthetic.current.colors
    var freeformText by rememberSaveable(brief.freeformIdea) { mutableStateOf(brief.freeformIdea) }
    var editingPaletteSlot by remember { mutableStateOf<Int?>(null) }

    var modelMenuOpen by remember { mutableStateOf(false) }
    var modelQuery by remember { mutableStateOf("") }
    var models by remember { mutableStateOf(emptyList<com.example.core.network.AiModelDescriptor>()) }
    var modelLoading by remember { mutableStateOf(false) }
    var modelError by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(modelMenuOpen, refresh) {
        if (modelMenuOpen) {
            modelLoading = true
            modelError = null
            try {
                models = loadModels()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                modelError = e.localizedMessage ?: "No se pudo cargar el catálogo."
            } finally {
                modelLoading = false
            }
        }
    }

    val resolvedFusion = remember(brief.aestheticBindings, allAesthetics) {
        PosterAestheticFusionEngine.resolve(brief.aestheticBindings, allAesthetics)
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 26.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
                Text("Modelo de generación", color = c.textPrimary, style = MaterialTheme.typography.titleMedium)
                Text("Gemini nativo o catálogo en vivo de OpenRouter.", color = c.textSecondary)
                OrbitActionButton(
                    text = (models.firstOrNull { it.id == brief.openRouterModelId }?.name
                        ?: brief.openRouterModelId.ifBlank { "Gemini nativo" }) + " ▾",
                    enabled = !isLoading,
                    onClick = { modelQuery = ""; modelMenuOpen = true }
                )
                if (modelMenuOpen) {
                    androidx.compose.ui.window.Dialog(onDismissRequest = { modelMenuOpen = false }) {
                        androidx.compose.material3.Surface(shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Seleccionar modelo", style = MaterialTheme.typography.titleLarge)
                                OrbitAdaptiveTextField(
                                    value = modelQuery,
                                    onValueChange = { modelQuery = it },
                                    placeholder = "Buscar modelo o proveedor...",
                                    maxLines = 1,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                androidx.compose.material3.TextButton(onClick = {
                                    onUpdateBrief { it.copy(openRouterModelId = "") }
                                    modelMenuOpen = false
                                }) { Text("Gemini nativo") }
                                if (modelLoading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                                modelError?.let { error ->
                                    Text(error, color = MaterialTheme.colorScheme.error)
                                    androidx.compose.material3.TextButton(onClick = { refresh++ }) { Text("Reintentar") }
                                }
                                val matches = remember(models, modelQuery) {
                                    val terms = modelQuery.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                                    models.filter { model -> terms.all { term ->
                                        model.name.contains(term, true) || model.id.contains(term, true)
                                    } }
                                }
                                if (!modelLoading && modelError == null && matches.isEmpty()) Text("No hay modelos coincidentes.")
                                LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                                    items(matches.size, key = { matches[it].id }) { index ->
                                        val model = matches[index]
                                        Column(Modifier.fillMaxWidth().clickable {
                                            onUpdateBrief { it.copy(openRouterModelId = model.id) }
                                            modelMenuOpen = false
                                        }.padding(vertical = 10.dp)) {
                                            Text(model.name, style = MaterialTheme.typography.bodyLarge)
                                            Text(model.id, style = MaterialTheme.typography.bodySmall)
                                            Text(if (model.modalityLabel.substringAfter("->", "").contains("image", true))
                                                "Generación de imagen" else "Diseño gráfico por texto",
                                                style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // 1. Freeform Natural Language Idea Parser
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Descripción Libre Inteligente", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Describe tu idea en lenguaje natural y la IA interpretará título, jerarquía, modo creativo y composición.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = freeformText,
                    onValueChange = {
                        freeformText = it
                        onUpdateBrief { b -> b.copy(freeformIdea = it) }
                    },
                    placeholder = "Ej. Cartel para concierto de synth-pop en Ciudad de México el 20 de octubre con estética Y2K cromada y aire retro...",
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("poster_brief_freeform_input")
                )
                Spacer(Modifier.height(8.dp))
                OrbitActionButton(
                    text = "Interpretar Idea y Autocompletar Brief",
                    onClick = { onParseFreeform(freeformText) },
                    enabled = !isLoading && freeformText.isNotBlank(),
                    accent = c.secondary,
                    modifier = Modifier.fillMaxWidth().testTag("poster_parse_freeform_btn")
                )
            }
        }

        // 2. Creative Modes (6 Modes)
        item {
            OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                Text("Modo de Creación", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text(
                    brief.creativeMode.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterCreativeMode.entries.forEach { mode ->
                        OrbitFilterChip(
                            selected = brief.creativeMode == mode,
                            onClick = { onUpdateBrief { it.copy(creativeMode = mode) } },
                            label = mode.label,
                            accent = accent
                        )
                    }
                }
            }
        }

        // 3. Structured Typography & Content Brief
        item {
            OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                Text("Contenido y Jerarquía del Cartel", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = brief.mainTitle,
                    onValueChange = { v -> onUpdateBrief { it.copy(mainTitle = v) } },
                    label = "Título principal",
                    placeholder = "Ej. PULSO SONORO",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("poster_brief_title")
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = brief.subtitle,
                    onValueChange = { v -> onUpdateBrief { it.copy(subtitle = v) } },
                    label = "Subtítulo",
                    placeholder = "Ej. Festival Nocturno de Arte Digital",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("poster_brief_subtitle")
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = brief.secondaryText,
                    onValueChange = { v -> onUpdateBrief { it.copy(secondaryText = v) } },
                    label = "Texto secundario / sello superior",
                    placeholder = "Ej. EDICIÓN LIMITADA · PRESENTA ORBIT",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = brief.additionalInfo,
                    onValueChange = { v -> onUpdateBrief { it.copy(additionalInfo = v) } },
                    label = "Información adicional (fechas, lugar, CTA)",
                    placeholder = "Ej. 18 NOV · 20:00H · TEATRO CENTRAL",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = brief.theme,
                    onValueChange = { v -> onUpdateBrief { it.copy(theme = v) } },
                    label = "Temática del póster",
                    placeholder = "Ej. Música electrónica, arquitectura brutalista, campaña",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = brief.compositionDescription,
                    onValueChange = { v -> onUpdateBrief { it.copy(compositionDescription = v) } },
                    label = "Descripción de composición deseada",
                    placeholder = "Ej. Foco geométrico central, diagonales dinámicas y amplio margen abajo",
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. Atelier Aesthetic DNA Integration + Multi-Aesthetic Fusion
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
                Text(
                    "ADN de Atelier & Fusión Multi-Estética",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Text(
                    "Activa 1 o fusiona hasta 3 estéticas reales de Atelier. La IA usará sus materiales, tipografía, iluminación y paleta reales.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allAesthetics.forEach { pkg ->
                        val selected = brief.aestheticBindings.any { it.aestheticId == pkg.id }
                        OrbitFilterChip(
                            selected = selected,
                            onClick = { onToggleAesthetic(pkg) },
                            label = pkg.name,
                            accent = parseHexColor(pkg.colors.primaryHex, accent)
                        )
                    }
                }

                if (brief.aestheticBindings.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Text("Balance de Fusión", style = MaterialTheme.typography.labelLarge, color = accent)
                    brief.aestheticBindings.forEach { binding ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                binding.aestheticName,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textPrimary,
                                modifier = Modifier.width(124.dp)
                            )
                            Slider(
                                value = binding.weight,
                                onValueChange = { w -> onUpdateWeight(binding.aestheticId, w) },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                val primaryPkg = resolvedFusion.primaryPackage
                Text(
                    "ADN activo (${resolvedFusion.fusionSummary}): ${primaryPkg.surfaceTreatment.label} · ${primaryPkg.materials.take(3).joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary
                )
            }
        }

        // 5. Text Strategy & Visual Model Quality
        item {
            OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                Text("Estrategia Tipográfica & Motor IA", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterTextStrategy.entries.forEach { st ->
                        OrbitFilterChip(
                            selected = brief.textStrategy == st,
                            onClick = {
                                val suggestedQuality = if (st == PosterTextStrategy.AI_INTEGRATED) {
                                    PosterImageQualityMode.PRO_TEXT_FIDELITY
                                } else brief.qualityMode
                                onUpdateBrief { it.copy(textStrategy = st, qualityMode = suggestedQuality) }
                            },
                            label = st.label,
                            accent = accent
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(brief.textStrategy.description, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                Spacer(Modifier.height(10.dp))
                Text("Motor Visual", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterImageQualityMode.entries.forEach { qm ->
                        OrbitFilterChip(
                            selected = brief.qualityMode == qm,
                            onClick = { onUpdateBrief { it.copy(qualityMode = qm) } },
                            label = qm.label,
                            accent = c.secondary
                        )
                    }
                }
            }
        }

        // 6. Format, Custom Dimensions, Complexity & Palette
        item {
            OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                Text("Orientación, Dimensiones y Densidad", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterAspectPreset.entries.forEach { fmt ->
                        OrbitFilterChip(
                            selected = brief.format == fmt,
                            onClick = { onUpdateBrief { it.copy(format = fmt) } },
                            label = fmt.label,
                            accent = accent
                        )
                    }
                }
                if (brief.format == PosterAspectPreset.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    var wInput by remember(brief.customWidthRatio) { mutableStateOf(brief.customWidthRatio.toString()) }
                    var hInput by remember(brief.customHeightRatio) { mutableStateOf(brief.customHeightRatio.toString()) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OrbitAdaptiveTextField(
                            value = wInput,
                            onValueChange = { raw ->
                                wInput = raw.filter { it.isDigit() }.take(2)
                                wInput.toIntOrNull()?.let { v ->
                                    onUpdateBrief { it.copy(customWidthRatio = v.coerceIn(1, 32)) }
                                }
                            },
                            label = "Proporción Ancho",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OrbitAdaptiveTextField(
                            value = hInput,
                            onValueChange = { raw ->
                                hInput = raw.filter { it.isDigit() }.take(2)
                                hInput.toIntOrNull()?.let { v ->
                                    onUpdateBrief { it.copy(customHeightRatio = v.coerceIn(1, 32)) }
                                }
                            },
                            label = "Proporción Alto",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Nivel de Complejidad Visual", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterComplexity.entries.forEach { cmp ->
                        OrbitFilterChip(
                            selected = brief.complexity == cmp,
                            onClick = { onUpdateBrief { it.copy(complexity = cmp) } },
                            label = cmp.label,
                            accent = accent
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Paleta Cromática", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    if (brief.customPaletteHex.isNotEmpty()) {
                        Text(
                            "Restablecer a Atelier",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.clickable { onUpdateBrief { it.copy(customPaletteHex = emptyList()) } }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                val shownPalette = brief.customPaletteHex.ifEmpty { resolvedFusion.blendedPaletteHex }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    shownPalette.forEachIndexed { index, hex ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, accent))
                                .border(1.5.dp, c.border, CircleShape)
                                .clickable { editingPaletteSlot = index }
                        )
                    }
                    if (shownPalette.size < 6) {
                        IconButton(
                            onClick = {
                                val next = shownPalette + "#00E5FF"
                                onUpdateBrief { it.copy(customPaletteHex = next) }
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Añadir color a paleta", tint = accent)
                        }
                    }
                }
            }
        }

        // 7. Primary Generate Button
        item {
            OrbitActionButton(
                text = if (isLoading) "Dirigiendo y Generando..." else "Dirigir y Generar Póster",
                onClick = onGenerate,
                enabled = !isLoading,
                icon = Icons.Default.AutoAwesome,
                accent = accent,
                modifier = Modifier.fillMaxWidth().testTag("poster_generate_button")
            )
        }
    }

    editingPaletteSlot?.let { slotIndex ->
        val currentList = brief.customPaletteHex.ifEmpty { resolvedFusion.blendedPaletteHex }
        val initialHex = currentList.getOrElse(slotIndex) { "#0084E8" }
        OrbitColorPickerDialog(
            title = "Color #${slotIndex + 1} del Póster",
            initialHex = initialHex,
            onSelectHex = { chosenHex ->
                val mutable = currentList.toMutableList()
                if (slotIndex in mutable.indices) mutable[slotIndex] = chosenHex
                onUpdateBrief { it.copy(customPaletteHex = mutable) }
                editingPaletteSlot = null
            },
            onDismiss = { editingPaletteSlot = null }
        )
    }
}
