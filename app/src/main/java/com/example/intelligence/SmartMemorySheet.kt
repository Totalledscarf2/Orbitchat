package com.example.intelligence

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.cardShape
import com.example.atelier.chipShape
import com.example.core.ai.SmartMemoryUpdateEvent
import com.example.core.local.MemoryCategory
import com.example.core.local.SmartMemoryConfig
import com.example.core.local.SmartMemoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SmartMemoryEventBanner(
    event: SmartMemoryUpdateEvent?,
    accent: Color,
    onInspect: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    AnimatedVisibility(visible = event != null && event.hasChanges, modifier = modifier) {
        if (event != null) {
            OrbitPanel(
                accentColor = accent,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_memory_event_banner")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Psychology,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = event.headline,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onInspect,
                        modifier = Modifier.testTag("smart_memory_banner_inspect")
                    ) {
                        Text("Ver", color = accent, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cerrar aviso de memoria",
                            tint = c.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmartMemoryAndPromptDialog(
    memories: List<SmartMemoryEntry>,
    config: SmartMemoryConfig,
    initialTab: Int = 0,
    onToggleAutoMemory: (Boolean) -> Unit,
    onToggleUseMemory: (Boolean) -> Unit,
    onAddManualMemory: (String, MemoryCategory) -> Unit,
    onUpdateMemory: (String, String, MemoryCategory) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onSaveGlobalPrompt: (prompt: String, enabled: Boolean, applyToSingulus: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.intelligence
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 720.dp),
            shape = aes.cardShape(),
            color = c.surfaceOpaque,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = accent)
                        Column {
                            Text(
                                text = "Memoria y Prompt Global",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.textPrimary
                            )
                            Text(
                                text = if (config.autoMemoryEnabled) {
                                    "Aprendizaje automático activo · ${memories.size} recuerdos"
                                } else {
                                    "Memoria automática en pausa · ${memories.size} recuerdos"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("smart_memory_dialog_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = c.textSecondary)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrbitFilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = "Memoria (${memories.size})",
                        accent = accent,
                        modifier = Modifier.testTag("smart_memory_tab_memories")
                    )
                    OrbitFilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = if (config.globalPromptEnabled && config.globalPrompt.isNotBlank()) {
                            "Prompt Global ●"
                        } else {
                            "Prompt Global"
                        },
                        accent = c.secondary,
                        modifier = Modifier.testTag("smart_memory_tab_global_prompt")
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (selectedTab == 0) {
                    SmartMemoriesTabContent(
                        memories = memories,
                        config = config,
                        accent = accent,
                        onToggleAutoMemory = onToggleAutoMemory,
                        onToggleUseMemory = onToggleUseMemory,
                        onAddManualMemory = onAddManualMemory,
                        onUpdateMemory = onUpdateMemory,
                        onTogglePin = onTogglePin,
                        onDeleteMemory = onDeleteMemory,
                        onClearAllMemories = onClearAllMemories,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    GlobalPromptTabContent(
                        config = config,
                        accent = accent,
                        onSaveGlobalPrompt = onSaveGlobalPrompt,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartMemoriesTabContent(
    memories: List<SmartMemoryEntry>,
    config: SmartMemoryConfig,
    accent: Color,
    onToggleAutoMemory: (Boolean) -> Unit,
    onToggleUseMemory: (Boolean) -> Unit,
    onAddManualMemory: (String, MemoryCategory) -> Unit,
    onUpdateMemory: (String, String, MemoryCategory) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors

    var newMemoryDraft by rememberSaveable { mutableStateOf("") }
    var newMemoryCategory by rememberSaveable { mutableStateOf(MemoryCategory.FACT) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var editingEntry by remember { mutableStateOf<SmartMemoryEntry?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    val filtered = remember(memories, searchQuery, filterCategory) {
        val q = searchQuery.trim().lowercase()
        memories.filter { entry ->
            val matchesCat = filterCategory == null || entry.category == filterCategory
            val matchesText = q.isBlank() || entry.content.lowercase().contains(q) || entry.category.label.lowercase().contains(q)
            matchesCat && matchesText
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 540.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guardar recuerdos automáticamente",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Text(
                            text = "Detecta tus gustos, proyectos, estilo y contexto al conversar sin tener que pedir 'recuerda esto'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = config.autoMemoryEnabled,
                        onCheckedChange = onToggleAutoMemory,
                        modifier = Modifier.testTag("smart_memory_auto_switch")
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Usar memorias en chats",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textPrimary
                        )
                        Text(
                            text = "Aplica tus recuerdos guardados en Chat y Code Studio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = config.useMemoryInConversations,
                        onCheckedChange = onToggleUseMemory,
                        modifier = Modifier.testTag("smart_memory_use_switch")
                    )
                }
            }
        }

        // Manual quick add
        item {
            OrbitPanel(contentPadding = PaddingValues(12.dp)) {
                Text("AGREGAR RECUERDO MANUAL", style = MaterialTheme.typography.labelSmall, color = accent)
                Spacer(Modifier.height(6.dp))
                OrbitAdaptiveTextField(
                    value = newMemoryDraft,
                    onValueChange = { newMemoryDraft = it },
                    placeholder = "Ej: Desarrollo en Kotlin y prefiero explicaciones concisas",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_memory_manual_input"),
                    maxLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        OrbitFilterChip(
                            selected = newMemoryCategory == cat,
                            onClick = { newMemoryCategory = cat },
                            label = cat.label,
                            accent = accent
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OrbitActionButton(
                    text = "Guardar en memoria",
                    icon = Icons.Default.Add,
                    enabled = newMemoryDraft.isNotBlank(),
                    accent = accent,
                    onClick = {
                        val toAdd = newMemoryDraft
                        newMemoryDraft = ""
                        onAddManualMemory(toAdd, newMemoryCategory)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_memory_manual_add_button")
                )
            }
        }

        if (memories.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (memories.size >= 4) {
                        OrbitAdaptiveTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Buscar en memoria...",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OrbitFilterChip(
                            selected = filterCategory == null,
                            onClick = { filterCategory = null },
                            label = "Todo (${memories.size})",
                            accent = accent
                        )
                        MemoryCategory.entries.forEach { cat ->
                            val count = memories.count { it.category == cat }
                            if (count > 0) {
                                OrbitFilterChip(
                                    selected = filterCategory == cat,
                                    onClick = { filterCategory = cat },
                                    label = "${cat.label} ($count)",
                                    accent = accent
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                OrbitPanel(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = if (memories.isEmpty()) {
                            "Aún no hay memorias guardadas. Conversa con normalidad y ORBIT irá recordando lo importante automáticamente."
                        } else {
                            "No hay recuerdos que coincidan con ese filtro."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                SmartMemoryItemCard(
                    entry = entry,
                    accent = accent,
                    onTogglePin = { onTogglePin(entry.id) },
                    onEdit = { editingEntry = entry },
                    onDelete = { onDeleteMemory(entry.id) }
                )
            }

            item {
                OutlinedButton(
                    onClick = { confirmClearAll = true },
                    shape = aes.chipShape(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Borrar toda la memoria (${memories.size})", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    editingEntry?.let { target ->
        var editText by remember(target.id) { mutableStateOf(target.content) }
        var editCat by remember(target.id) { mutableStateOf(target.category) }
        AlertDialog(
            onDismissRequest = { editingEntry = null },
            containerColor = c.surfaceOpaque,
            title = { Text("Editar recuerdo", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitAdaptiveTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        placeholder = "Contenido del recuerdo",
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MemoryCategory.entries.forEach { cat ->
                            OrbitFilterChip(
                                selected = editCat == cat,
                                onClick = { editCat = cat },
                                label = cat.label,
                                accent = accent
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editText.isNotBlank(),
                    onClick = {
                        onUpdateMemory(target.id, editText, editCat)
                        editingEntry = null
                    }
                ) {
                    Text("Guardar", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Borrar toda la memoria?", color = c.textPrimary) },
            text = { Text("Se eliminarán los ${memories.size} recuerdos guardados en ORBIT.", color = c.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllMemories()
                        confirmClearAll = false
                    }
                ) {
                    Text("Borrar todo", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SmartMemoryItemCard(
    entry: SmartMemoryEntry,
    accent: Color,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val dateLabel = remember(entry.updatedAtMillis) {
        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(entry.updatedAtMillis))
    }

    OrbitPanel(
        accentColor = if (entry.pinned) accent else c.border,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.testTag("smart_memory_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(aes.chipShape())
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = entry.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "${entry.source} · $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = entry.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textPrimary
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Row {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = if (entry.pinned) "Desfijar recuerdo" else "Fijar recuerdo",
                            tint = if (entry.pinned) accent else c.textSecondary.copy(alpha = 0.55f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Editar recuerdo",
                            tint = c.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar recuerdo",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalPromptTabContent(
    config: SmartMemoryConfig,
    accent: Color,
    onSaveGlobalPrompt: (prompt: String, enabled: Boolean, applyToSingulus: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val singulusAccent = aes.departmentAccents.singulus

    var promptDraft by rememberSaveable(config.globalPrompt) { mutableStateOf(config.globalPrompt) }
    var promptEnabled by rememberSaveable(config.globalPromptEnabled) { mutableStateOf(config.globalPromptEnabled) }
    var applyToSingulus by rememberSaveable(config.applyGlobalPromptToSingulus) { mutableStateOf(config.applyGlobalPromptToSingulus) }
    var savedFeedback by remember { mutableStateOf(false) }

    val presets = listOf(
        "Directo y práctico" to "Sé directo, claro y práctico. Evita introducciones largas, ve directo a la solución y usa listas cuando mejore la lectura.",
        "Tutor paso a paso" to "Explica paso a paso con ejemplos claros y sencillos, verificando que haya entendido antes de avanzar a detalles complejos.",
        "Ingeniero Android" to "Responde con nivel senior en Kotlin, Jetpack Compose y Material 3, priorizando código limpio y sin placeholders.",
        "Respuestas breves" to "Responde en español natural de forma concisa (máximo 2-3 párrafos) salvo que te pida análisis profundo."
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Activar Prompt Global", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(
                        "Instrucciones permanentes que guían cómo responde la IA en Intelligence y Code Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = promptEnabled,
                    onCheckedChange = {
                        promptEnabled = it
                        savedFeedback = false
                        onSaveGlobalPrompt(promptDraft, it, applyToSingulus)
                    },
                    modifier = Modifier.testTag("global_prompt_enabled_switch")
                )
            }
        }

        // Dedicated Singulus scope switch
        OrbitPanel(
            accentColor = if (applyToSingulus) singulusAccent else c.border,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Face,
                        contentDescription = null,
                        tint = if (applyToSingulus) singulusAccent else c.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Aplicar Prompt Global en Singulus",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (applyToSingulus) {
                                "Activado: las identidades de Singulus también seguirán tu prompt global."
                            } else {
                                "Desactivado: Singulus conserva sus personalidades 100% independientes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (applyToSingulus) singulusAccent else c.textSecondary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = applyToSingulus,
                    onCheckedChange = {
                        applyToSingulus = it
                        savedFeedback = false
                        onSaveGlobalPrompt(promptDraft, promptEnabled, it)
                    },
                    modifier = Modifier.testTag("global_prompt_singulus_switch")
                )
            }
        }

        OrbitPanel(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("INSTRUCCIONES GLOBALES", style = MaterialTheme.typography.labelSmall, color = accent)
                Text("${promptDraft.length}/4000", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
            Spacer(Modifier.height(8.dp))
            OrbitAdaptiveTextField(
                value = promptDraft,
                onValueChange = {
                    promptDraft = it
                    savedFeedback = false
                },
                placeholder = "Ej: Háblame siempre de tú, sé directo, prioriza ejemplos reales y responde en español...",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .testTag("global_prompt_text_input"),
                maxLines = 8
            )

            Spacer(Modifier.height(10.dp))
            Text("PLANTILLAS RÁPIDAS", style = MaterialTheme.typography.labelSmall, color = c.secondary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { (label, body) ->
                    OrbitFilterChip(
                        selected = false,
                        onClick = {
                            promptDraft = body
                            savedFeedback = false
                        },
                        label = label,
                        accent = c.secondary
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrbitActionButton(
                    text = if (savedFeedback) "Prompt global guardado" else "Guardar Prompt Global",
                    icon = if (savedFeedback) Icons.Default.Check else Icons.Default.AutoAwesome,
                    accent = accent,
                    onClick = {
                        onSaveGlobalPrompt(promptDraft, promptEnabled, applyToSingulus)
                        savedFeedback = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("global_prompt_save_button")
                )
                if (promptDraft.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            promptDraft = ""
                            onSaveGlobalPrompt("", promptEnabled, applyToSingulus)
                            savedFeedback = true
                        },
                        shape = aes.chipShape()
                    ) {
                        Text("Limpiar", color = c.textSecondary)
                    }
                }
            }
        }
    }
}
