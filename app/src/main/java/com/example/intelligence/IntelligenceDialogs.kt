package com.example.intelligence

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitPanel
import com.example.core.network.AiModelDescriptor
import com.example.core.network.SecretsConfig
import org.json.JSONArray
import java.text.Normalizer
import java.text.NumberFormat
import java.util.Locale

private const val QUICK_MODELS_PREFS = "orbit_quick_models"
private const val PINNED_MODELS_KEY = "pinned_ids"
private const val RECENT_MODELS_KEY = "recent_ids"
private const val MAX_RECENT_MODELS = 8
private val modelSearchDiacritics = Regex("\\p{Mn}+")

private fun modelSearchText(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFD).replace(modelSearchDiacritics, "").lowercase(Locale.ROOT)

private fun decodeModelOrder(raw: String?): List<String> = runCatching {
    val array = JSONArray(raw ?: "[]")
    (0 until array.length()).map { array.optString(it) }.filter(String::isNotBlank).distinct()
}.getOrDefault(emptyList())

private fun encodeModelOrder(ids: List<String>): String =
    JSONArray().apply { ids.forEach { put(it) } }.toString()

private fun AiModelDescriptor.modelProviderLabel(): String =
    when (provider) {
        "openrouter" -> "OpenRouter · ${id.substringBefore('/')}"
        "firebase_ai" -> if (SecretsConfig.isGeminiConfigured) "Gemini · clave propia" else "Gemini · Firebase"
        else -> provider
    }

private val quickFamilyVersion = Regex("""-(\d+)(?:[.\-](\d+))?""")
private val specialistModelId = Regex(
    """(?:^|[-:/])(image|images|audio|video|realtime|speech|tts|stt|transcribe|embedding|embeddings|rerank|moderation|codex|deep-research)(?:[-:/]|$)"""
)

private fun quickFamilyModels(catalog: List<AiModelDescriptor>): List<AiModelDescriptor> {
    val chat = catalog.filter { model ->
        val slug = model.id.lowercase(Locale.ROOT)
        val modalities = model.modalityLabel.lowercase(Locale.ROOT).split("->")
        modalities.size == 2 && "text" in modalities[0].split('+', ',').map { it.trim() } &&
            modalities[1].trim() == "text" && !specialistModelId.containsMatchIn(slug)
    }
    val families = listOf<(AiModelDescriptor) -> Boolean>(
        { it.id.startsWith("openai/gpt-", ignoreCase = true) },
        { it.id.startsWith("anthropic/claude-", ignoreCase = true) },
        { it.id.startsWith("google/gemini-", ignoreCase = true) ||
            (it.provider == "firebase_ai" && it.id.startsWith("gemini-", ignoreCase = true)) }
    )
    fun version(slug: String, component: Int) =
        quickFamilyVersion.find(slug.substringAfter('/'))?.groupValues?.getOrNull(component)?.toIntOrNull() ?: 0
    return families.mapNotNull { family ->
        chat.filter(family).sortedWith(
            compareByDescending<AiModelDescriptor> { it.provider == "openrouter" }
                .thenBy { ':' in it.id || "-preview" in it.id || "-experimental" in it.id }
                .thenBy { "-mini" in it.id || "-nano" in it.id || "-lite" in it.id ||
                    "-haiku" in it.id || "-oss" in it.id || "-pro" in it.id || "-opus" in it.id }
                .thenByDescending { version(it.id, 1) }
                .thenByDescending { version(it.id, 2) }
                .thenBy { it.id }
        ).firstOrNull()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelCatalogDialog(
    models: List<AiModelDescriptor>,
    selectedModel: AiModelDescriptor?,
    isRefreshing: Boolean,
    statusMessage: String?,
    onRefresh: () -> Unit,
    onSelect: (AiModelDescriptor) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    val context = LocalContext.current
    val preferences = remember(context) {
        context.applicationContext.getSharedPreferences(QUICK_MODELS_PREFS, Context.MODE_PRIVATE)
    }
    var pinnedIds by remember(preferences) {
        mutableStateOf(decodeModelOrder(preferences.getString(PINNED_MODELS_KEY, null)))
    }
    var recentIds by remember(preferences) {
        mutableStateOf(decodeModelOrder(preferences.getString(RECENT_MODELS_KEY, null)))
    }
    var filterText by rememberSaveable { mutableStateOf("") }
    var visionOnly by rememberSaveable { mutableStateOf(false) }
    var filesOnly by rememberSaveable { mutableStateOf(false) }
    var toolsOnly by rememberSaveable { mutableStateOf(false) }
    val hasFilters = filterText.isNotBlank() || visionOnly || filesOnly || toolsOnly
    val filtered = remember(models, filterText, visionOnly, filesOnly, toolsOnly) {
        val terms = modelSearchText(filterText).split(Regex("\\s+")).filter(String::isNotBlank)
        models.distinctBy { it.id }.filter { model ->
            (!visionOnly || model.supportsVision) &&
                (!filesOnly || model.supportsFiles) &&
                (!toolsOnly || model.supportsTools) &&
                (terms.isEmpty() || modelSearchText(buildString {
                    append("${model.name} ${model.id} ${model.modelProviderLabel()} ${model.description}")
                    if (model.supportsVision) append(" visión imágenes")
                    if (model.supportsFiles) append(" archivos PDF")
                    if (model.supportsTools) append(" herramientas")
                }).let { search -> terms.all { search.contains(it) } })
        }
    }
    val byId = remember(filtered) { filtered.associateBy { it.id } }
    val pinned = remember(byId, pinnedIds) { pinnedIds.mapNotNull(byId::get) }
    val shortcuts = remember(filtered, pinnedIds, hasFilters) {
        if (pinnedIds.isEmpty() && !hasFilters) quickFamilyModels(filtered) else emptyList()
    }
    val shortcutIds = remember(shortcuts) { shortcuts.map { it.id }.toSet() }
    val recent = remember(byId, recentIds, pinnedIds, shortcutIds) {
        val excluded = pinnedIds.toSet() + shortcutIds
        recentIds.filterNot { it in excluded }.mapNotNull(byId::get)
    }
    val current = remember(byId, selectedModel?.id, pinnedIds, recentIds, shortcutIds) {
        byId[selectedModel?.id]?.takeUnless { it.id in pinnedIds || it.id in recentIds || it.id in shortcutIds }
    }
    val other = remember(filtered, pinned, shortcuts, recent, current) {
        val shown = (pinned + shortcuts + recent + listOfNotNull(current)).map { it.id }.toSet()
        filtered.filterNot { it.id in shown }
    }

    fun togglePin(id: String) {
        pinnedIds = if (id in pinnedIds) pinnedIds.filterNot { it == id } else pinnedIds + id
        preferences.edit().putString(PINNED_MODELS_KEY, encodeModelOrder(pinnedIds)).apply()
    }

    fun select(model: AiModelDescriptor) {
        recentIds = (listOf(model.id) + recentIds.filterNot { it == model.id }).take(MAX_RECENT_MODELS)
        preferences.edit().putString(RECENT_MODELS_KEY, encodeModelOrder(recentIds)).apply()
        onSelect(model)
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = c.surfaceOpaque,
        labelColor = c.textPrimary,
        selectedContainerColor = c.primary.copy(alpha = .18f),
        selectedLabelColor = c.textPrimary
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Cambiar modelo", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualizar catálogo de OpenRouter", tint = c.primary)
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item("search") {
                    OutlinedTextField(
                        value = filterText,
                        onValueChange = { filterText = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = c.primary) },
                        label = { Text("Buscar modelos") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedLabelColor = c.primary,
                            unfocusedLabelColor = c.textPrimary,
                            cursorColor = c.primary,
                            focusedBorderColor = c.primary
                        )
                    )
                }
                item("filters") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = visionOnly, onClick = { visionOnly = !visionOnly }, label = { Text("Visión") }, colors = chipColors)
                        FilterChip(selected = filesOnly, onClick = { filesOnly = !filesOnly }, label = { Text("Archivos") }, colors = chipColors)
                        FilterChip(selected = toolsOnly, onClick = { toolsOnly = !toolsOnly }, label = { Text("Herramientas") }, colors = chipColors)
                    }
                }
                if (!statusMessage.isNullOrBlank() || isRefreshing) {
                    item("status") {
                        Text(
                            if (isRefreshing) "Actualizando catálogo…" else statusMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textPrimary
                        )
                    }
                }
                if (pinned.isNotEmpty()) {
                    item("pinned-header") { ModelSelectorSection("Fijados") }
                    items(pinned, key = { "pin:${it.id}" }) { model ->
                        QuickModelRow(model, model.id == selectedModel?.id, true, { select(model) }, { togglePin(model.id) })
                    }
                }
                if (shortcuts.isNotEmpty()) {
                    item("quick-header") { ModelSelectorSection("Acceso rápido") }
                    items(shortcuts, key = { "quick:${it.id}" }) { model ->
                        QuickModelRow(model, model.id == selectedModel?.id, false, { select(model) }, { togglePin(model.id) })
                    }
                }
                if (recent.isNotEmpty()) {
                    item("recents-header") { ModelSelectorSection("Recientes") }
                    items(recent, key = { "recent:${it.id}" }) { model ->
                        QuickModelRow(model, model.id == selectedModel?.id, false, { select(model) }, { togglePin(model.id) })
                    }
                }
                if (current != null) {
                    item("current-header") { ModelSelectorSection("Modelo actual") }
                    item("current:${current.id}") {
                        QuickModelRow(current, true, false, { select(current) }, { togglePin(current.id) })
                    }
                }
                if (other.isNotEmpty()) {
                    item("other-header") {
                        ModelSelectorSection(if (hasFilters) "Más coincidencias" else "Catálogo")
                    }
                    items(other, key = { "catalog:${it.id}" }) { model ->
                        QuickModelRow(model, model.id == selectedModel?.id, false, { select(model) }, { togglePin(model.id) })
                    }
                }
                if (filtered.isEmpty() && !isRefreshing) {
                    item("empty") {
                        Text(
                            if (hasFilters) "Ningún modelo coincide con estos filtros." else "No hay modelos en el catálogo. Actualiza para volver a intentar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary
                        )
                        if (hasFilters) {
                            TextButton(onClick = {
                                filterText = ""
                                visionOnly = false
                                filesOnly = false
                                toolsOnly = false
                            }) { Text("Limpiar filtros", color = c.primary) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = c.primary) }
        }
    )
}

@Composable
private fun ModelSelectorSection(label: String) {
    val c = LocalOrbitAesthetic.current.colors
    Text(label, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
}

@Composable
private fun QuickModelRow(
    model: AiModelDescriptor,
    selected: Boolean,
    pinned: Boolean,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    val prices = remember(model.promptPricePerMillion, model.completionPricePerMillion) {
        val nf = NumberFormat.getNumberInstance().apply {
            maximumFractionDigits = 6
            minimumFractionDigits = 0
        }
        fun value(price: Double) = when {
            !price.isFinite() || price < 0 -> "—"
            price > 0 && price < .000001 -> "< ${nf.format(.000001)}"
            else -> nf.format(price)
        }
        "Entrada: ${value(model.promptPricePerMillion)} · Salida: ${value(model.completionPricePerMillion)} USD/1 M tokens"
    }
    OrbitPanel(
        modifier = Modifier.fillMaxWidth(),
        accentColor = if (selected) c.primary else null,
        contentPadding = PaddingValues(0.dp),
        compactFrame = true
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onSelect).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(model.name, color = c.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(model.modelProviderLabel())
                        if (selected) append(" · Actual")
                        if (model.contextLength > 0) append(" · ${model.contextLength / 1000}k contexto")
                    },
                    color = c.textPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
                val capabilities = buildList {
                    if (model.supportsVision) add("Visión")
                    if (model.supportsFiles) add("Archivos")
                    if (model.supportsTools) add("Herramientas")
                }
                if (capabilities.isNotEmpty()) {
                    Text(capabilities.joinToString(" · "), color = c.textPrimary, style = MaterialTheme.typography.labelSmall)
                }
                if (model.provider == "openrouter") {
                    Text(prices, color = c.textPrimary, style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    if (pinned) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = if (pinned) "Quitar de fijados: ${model.name}" else "Fijar modelo: ${model.name}",
                    tint = if (pinned) c.primary else c.textPrimary
                )
            }
        }
    }
}

@Composable
fun GenerationParamsDialog(
    temperature: Double,
    maxTokens: Int,
    autonomousSearch: Boolean,
    onApply: (Double, Int, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    var temp by remember { mutableFloatStateOf(temperature.toFloat()) }
    var maxTok by remember { mutableFloatStateOf(maxTokens.toFloat()) }
    var autoSearch by remember { mutableStateOf(autonomousSearch) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = { Text("Parámetros de Generación", style = MaterialTheme.typography.titleLarge, color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Temperatura: ${"%.2f".format(temp)}", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Slider(value = temp, onValueChange = { temp = it }, valueRange = 0f..1.5f)
                }
                Column {
                    Text("Máximo de tokens de salida: ${maxTok.toInt()}", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Slider(value = maxTok, onValueChange = { maxTok = it }, valueRange = 512f..8192f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Búsqueda autónoma Tavily", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text("Permite al modelo OpenRouter decidir cuándo buscar en Tavily (1 token).", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    Switch(checked = autoSearch, onCheckedChange = { autoSearch = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(temp.toDouble(), maxTok.toInt(), autoSearch) }) {
                Text("Aplicar", color = c.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = c.textSecondary) }
        }
    )
}
