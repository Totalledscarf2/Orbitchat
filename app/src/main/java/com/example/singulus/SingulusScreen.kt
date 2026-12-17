package com.example.singulus

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.chipShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Tune
import com.example.core.firebase.SingulusIdentity
import com.example.core.firebase.SingulusMemory
import com.example.customization.SingulusPillarSettings
import com.example.intelligence.ChatMessageActionRow
import com.example.intelligence.OrbitMarkdownText
import java.util.Locale

@Composable
fun SingulusScreen(
    viewModel: SingulusViewModel,
    settings: SingulusPillarSettings = SingulusPillarSettings(),
    onOpenCustomization: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.singulus

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val identities by viewModel.identities.collectAsStateWithLifecycle()
    val memories by viewModel.selectedIdentityMemories.collectAsStateWithLifecycle()
    val memConfig by viewModel.smartMemoryConfig.collectAsStateWithLifecycle()
    val selectedIdentity = identities.firstOrNull { it.id == uiState.selectedIdentityId } ?: identities.firstOrNull()

    // 0=My Singulus, 1=Interact, 2=Appearance Studio, 3=Identity & Personality, 4=Isolated Memories
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var draftIdentity by remember(selectedIdentity?.id) {
        mutableStateOf(selectedIdentity ?: SingulusIdentity())
    }
    val context = LocalContext.current

    // On-device Android TTS for authorized voice playback
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }
    DisposableEffect(tts) {
        onDispose { tts.shutdown() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OrbitDepartmentHeader(
            title = "Singulus",
            subtitle = "Identidades artificiales · Apariencia, personalidad y memoria aislada",
            accent = accent,
            badge = selectedIdentity?.let { "IDENTIDAD ARTIFICIAL ACTIVA: ${it.name.uppercase()}" } ?: "MY SINGULUS (${identities.size})",
            trailing = {
                Row {
                    IconButton(onClick = onOpenCustomization) {
                        Icon(Icons.Default.Tune, contentDescription = "Personalizar Singulus", tint = accent)
                    }
                    IconButton(
                        onClick = {
                            draftIdentity = SingulusIdentity()
                            viewModel.selectIdentity(null)
                            activeTab = 3
                        },
                        modifier = Modifier.testTag("singulus_create_new_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nueva identidad", tint = accent)
                    }
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "My Singulus",
                1 to "Conversar",
                2 to "Appearance Studio",
                3 to "Personalidad",
                4 to "Memorias (${memories.count { it.kind == "memory" }})"
            ).forEach { (idx, label) ->
                OrbitFilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = label,
                    accent = accent
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Global Prompt scope switch directly inside Singulus
        OrbitPanel(
            accentColor = if (memConfig.applyGlobalPromptToSingulus && memConfig.globalPromptEnabled && memConfig.globalPrompt.isNotBlank()) accent else c.border,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prompt Global en Singulus",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary
                    )
                    Text(
                        text = when {
                            memConfig.globalPrompt.isBlank() -> "Sin prompt global guardado aún (configúralo en Intelligence → Memoria)."
                            !memConfig.globalPromptEnabled -> "Prompt global pausado globalmente."
                            memConfig.applyGlobalPromptToSingulus -> "Activo: tu prompt global también guía a estas identidades."
                            else -> "Desactivado: Singulus ignora el prompt global y mantiene sus roles puros."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (memConfig.applyGlobalPromptToSingulus && memConfig.globalPrompt.isNotBlank()) accent else c.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = memConfig.applyGlobalPromptToSingulus,
                    onCheckedChange = viewModel::setApplyGlobalPromptToSingulus,
                    modifier = Modifier.testTag("singulus_global_prompt_switch")
                )
            }
        }

        uiState.lastAutoMemoryNote?.let { note ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(note, style = MaterialTheme.typography.labelMedium, color = accent, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { viewModel.clearNotices() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        uiState.statusMessage?.let { msg ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = accent, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.clearNotices() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = accent)
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(12.dp)) {
                Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(8.dp))

        when (activeTab) {
            0 -> MySingulusTab(
                identities = identities,
                selectedId = selectedIdentity?.id,
                settings = settings,
                onSelect = {
                    viewModel.selectIdentity(it.id)
                    draftIdentity = it
                    activeTab = 1
                },
                onCreateCustom = {
                    draftIdentity = SingulusIdentity()
                    viewModel.selectIdentity(null)
                    activeTab = 3
                },
                onDelete = viewModel::deleteIdentity,
                onBookmark = viewModel::bookmarkIdentity,
                onExport = { id ->
                    val json = viewModel.exportIdentityJson(id, if (id.id == selectedIdentity?.id) memories else emptyList())
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "ORBIT Singulus Backup: ${id.name}")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Exportar identidad Singulus"))
                },
                accent = accent,
                modifier = Modifier.weight(1f)
            )

            1 -> SingulusInteractionTab(
                identity = selectedIdentity,
                memories = memories,
                showMemoryCount = settings.showMemoryCount,
                isGenerating = uiState.isChatGenerating,
                streamingReply = uiState.streamingReply,
                onSend = { msg -> selectedIdentity?.let { viewModel.sendMessageToIdentity(it, msg) } },
                onStopGeneration = { selectedIdentity?.let { viewModel.stopChatGeneration(it.id) } },
                onRegenerateLast = { selectedIdentity?.let { viewModel.regenerateLastReply(it) } },
                onClearChat = { selectedIdentity?.let { viewModel.clearIdentityChat(it.id) } },
                onSpeak = { text ->
                    if (ttsReady) {
                        val locale = if (selectedIdentity?.language?.contains("English", ignoreCase = true) == true) {
                            Locale.US
                        } else {
                            Locale("es", "ES")
                        }
                        tts.language = locale
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "singulus_tts")
                    }
                },
                onOpenLibrary = { activeTab = 0 },
                accent = accent,
                modifier = Modifier.weight(1f)
            )

            2 -> AppearanceStudioTab(
                identity = draftIdentity,
                isGeneratingPortrait = uiState.isGeneratingPortrait,
                onChange = { draftIdentity = it },
                onGeneratePortrait = { ref ->
                    viewModel.generatePortrait(draftIdentity, ref)
                },
                onSave = { viewModel.saveIdentity(draftIdentity) },
                accent = accent,
                modifier = Modifier.weight(1f)
            )

            3 -> PersonalityEditorTab(
                loadModels = viewModel::loadPosterModels,
                identity = draftIdentity,
                isSaving = uiState.isSaving,
                onChange = { draftIdentity = it },
                onSave = { viewModel.saveIdentity(draftIdentity) },
                accent = accent,
                modifier = Modifier.weight(1f)
            )

            4 -> IsolatedMemoriesTab(
                identity = selectedIdentity,
                memories = memories,
                onAddMemory = { content, imp ->
                    selectedIdentity?.let { viewModel.addIsolatedMemory(it.id, content, imp) }
                },
                onUpdateMemory = { memId, content, imp ->
                    selectedIdentity?.let { viewModel.updateIsolatedMemory(it.id, memId, content, imp) }
                },
                onDeleteMemory = { memId ->
                    selectedIdentity?.let { viewModel.deleteMemory(it.id, memId) }
                },
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MySingulusTab(
    identities: List<SingulusIdentity>,
    selectedId: String?,
    settings: SingulusPillarSettings,
    onSelect: (SingulusIdentity) -> Unit,
    onCreateCustom: () -> Unit,
    onDelete: (String) -> Unit,
    onBookmark: (SingulusIdentity) -> Unit,
    onExport: (SingulusIdentity) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val portraitShape = RoundedCornerShape(settings.portraitCornerDp.dp)
    var deletingIdentity by remember { mutableStateOf<SingulusIdentity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (identities.isEmpty()) {
            item {
                OrbitPanel(accentColor = accent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Face, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Crea tu primera identidad artificial", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                            Text("Personaliza nombre, arquetipo, apariencia y memorias aisladas", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Cada identidad de Singulus se diseña desde cero con personalidad, apariencia, límites e historial completamente aislados. No se permiten suplantaciones de personas reales.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    OrbitActionButton(
                        text = "Crear identidad personalizada",
                        icon = Icons.Default.Add,
                        onClick = onCreateCustom,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth().testTag("singulus_create_empty_button")
                    )
                }
            }
        }

        val rows = if (settings.galleryLayout == "GRID") identities.chunked(2) else identities.map { listOf(it) }
        items(rows, key = { it.joinToString("_") { id -> id.id } }) { rowIds ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowIds.forEach { id ->
                    val portrait = remember(id.portraitBase64) { decodePortraitBase64(id.portraitBase64) }
                    OrbitPanel(
                        accentColor = if (id.id == selectedId) accent else null,
                        onClick = { onSelect(id) },
                        modifier = Modifier.weight(1f)
                    ) {
                        if (settings.galleryLayout == "SPOTLIGHT" || settings.galleryLayout == "GRID") {
                            if (portrait != null) {
                                Image(
                                    bitmap = portrait.asImageBitmap(),
                                    contentDescription = id.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (settings.galleryLayout == "SPOTLIGHT") 170.dp else 110.dp)
                                        .clip(portraitShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (settings.galleryLayout == "SPOTLIGHT") 170.dp else 110.dp)
                                        .clip(portraitShape)
                                        .background(c.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Face, contentDescription = null, tint = accent, modifier = Modifier.size(36.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(id.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (settings.showPersonalityTags) {
                                Text(id.archetype, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (portrait != null) {
                                    Image(
                                        bitmap = portrait.asImageBitmap(),
                                        contentDescription = id.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(60.dp).clip(portraitShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.size(60.dp).clip(portraitShape).background(c.surfaceElevated),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Face, contentDescription = null, tint = accent)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(id.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                    if (settings.showPersonalityTags) {
                                        Text("${id.archetype} · IDENTIDAD ARTIFICIAL", style = MaterialTheme.typography.labelSmall, color = accent)
                                    }
                                    if (id.bio.isNotBlank()) {
                                        Text(id.bio, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { onBookmark(id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = "Guardar en Colecciones", tint = c.secondary)
                            }
                            IconButton(onClick = { onExport(id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Default.Share, contentDescription = "Exportar respaldo JSON", tint = accent)
                            }
                            IconButton(onClick = { deletingIdentity = id }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar identidad", tint = c.textSecondary)
                            }
                        }
                    }
                }
                if (settings.galleryLayout == "GRID" && rowIds.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    deletingIdentity?.let { id ->
        AlertDialog(
            onDismissRequest = { deletingIdentity = null },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Eliminar identidad \"${id.name}\"?", color = c.textPrimary) },
            text = {
                Text(
                    "Se eliminará su perfil, apariencia, conversación y memorias aisladas. Si quieres conservarla antes, expórtala en JSON.",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(id.id)
                        deletingIdentity = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingIdentity = null }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SingulusInteractionTab(
    identity: SingulusIdentity?,
    memories: List<SingulusMemory>,
    showMemoryCount: Boolean,
    isGenerating: Boolean,
    streamingReply: String,
    onSend: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateLast: () -> Unit,
    onClearChat: () -> Unit,
    onSpeak: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var input by rememberSaveable { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    if (identity == null) {
        OrbitPanel(modifier = modifier) {
            Text("Selecciona o crea una identidad en My Singulus para conversar.", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
            Spacer(Modifier.height(10.dp))
            OrbitActionButton(text = "Ir a My Singulus", onClick = onOpenLibrary, accent = accent)
        }
        return
    }

    val chatEntries = memories.filter { it.kind == "chat_user" || it.kind == "chat_persona" }

    LaunchedEffect(chatEntries.size, streamingReply.length, isGenerating) {
        val total = chatEntries.size + if (isGenerating) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OrbitPanel(accentColor = accent, contentPadding = PaddingValues(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showMemoryCount) {
                        "AVISO DE TRANSPARENCIA: ${identity.name} es una identidad artificial de Singulus con memoria aislada (${memories.count { it.kind == "memory" }} recuerdos)."
                    } else {
                        "AVISO DE TRANSPARENCIA: ${identity.name} es una identidad artificial de Singulus."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                if (chatEntries.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("singulus_clear_chat_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = "Limpiar conversación",
                            tint = c.textSecondary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            itemsIndexed(
                items = chatEntries,
                key = { index, it -> it.id.ifBlank { "${index}_${it.content.hashCode()}" } }
            ) { index, item ->
                val isUser = item.kind == "chat_user"
                val showRegen = index == chatEntries.lastIndex && !isUser && !isGenerating
                OrbitPanel(accentColor = if (isUser) c.border else accent, contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isUser) "TÚ" else identity.name.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (isUser) c.textSecondary else accent)
                        if (!isUser) {
                            IconButton(onClick = { onSpeak(item.content) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "Escuchar voz", tint = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OrbitMarkdownText(
                        markdown = item.content,
                        textColor = c.textPrimary,
                        accentColor = accent
                    )
                    ChatMessageActionRow(
                        content = item.content,
                        accentColor = accent,
                        isUser = isUser,
                        showRegenerate = showRegen,
                        onRegenerate = onRegenerateLast,
                        onEditPrompt = { input = item.content }
                    )
                }
            }
            if (isGenerating) {
                item {
                    OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            Text("${identity.name} pensando...", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                        if (streamingReply.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            OrbitMarkdownText(
                                markdown = streamingReply,
                                textColor = c.textPrimary,
                                accentColor = accent
                            )
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OrbitAdaptiveTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Habla con ${identity.name}...",
                modifier = Modifier.weight(1f),
                maxLines = 3
            )
            IconButton(
                onClick = {
                    if (isGenerating) {
                        onStopGeneration()
                    } else {
                        val toSend = input
                        input = ""
                        onSend(toSend)
                    }
                },
                enabled = isGenerating || input.isNotBlank(),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("singulus_send_button")
            ) {
                if (isGenerating) {
                    Icon(Icons.Default.Stop, contentDescription = "Detener respuesta", tint = MaterialTheme.colorScheme.error)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = accent)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Limpiar chat con ${identity.name}?", color = c.textPrimary) },
            text = {
                Text(
                    "Se borrarán solo los mensajes del chat actual. Las memorias aisladas (${memories.count { it.kind == "memory" }}) permanecerán intactas.",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearChat()
                        showClearConfirm = false
                    }
                ) {
                    Text("Limpiar chat", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun AppearanceStudioTab(
    identity: SingulusIdentity,
    isGeneratingPortrait: Boolean,
    onChange: (SingulusIdentity) -> Unit,
    onGeneratePortrait: (Bitmap?) -> Unit,
    onSave: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val context = LocalContext.current
    var refBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                refBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            }
        }
    }

    val savedPortrait = remember(identity.portraitBase64) { decodePortraitBase64(identity.portraitBase64) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Appearance Studio (Nano Banana 2.1)", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                if (savedPortrait != null) {
                    Image(
                        bitmap = savedPortrait.asImageBitmap(),
                        contentDescription = "Retrato de ${identity.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(210.dp).clip(aes.chipShape())
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = identity.appearanceDescription,
                    onValueChange = { onChange(identity.copy(appearanceDescription = it)) },
                    label = { Text("Descripción general de apariencia") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = identity.clothingStyle,
                    onValueChange = { onChange(identity.copy(clothingStyle = it)) },
                    label = { Text("Vestimenta") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = identity.hairStyle,
                    onValueChange = { onChange(identity.copy(hairStyle = it)) },
                    label = { Text("Peinado") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = identity.facialFeatures,
                    onValueChange = { onChange(identity.copy(facialFeatures = it)) },
                    label = { Text("Rasgos faciales") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = identity.expression,
                    onValueChange = { onChange(identity.copy(expression = it)) },
                    label = { Text("Expresión") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(6.dp))
                    Text(if (refBitmap != null) "Referencia visual cargada (cambiar)" else "Adjuntar referencia visual opcional", color = accent)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitActionButton(
                        text = if (isGeneratingPortrait) "Generando (30-60s)..." else "Generar Retrato IA",
                        icon = Icons.Default.AutoAwesome,
                        enabled = identity.name.isNotBlank() && !isGeneratingPortrait,
                        onClick = { onGeneratePortrait(refBitmap) },
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    OrbitActionButton(
                        text = "Guardar",
                        icon = Icons.Default.Save,
                        onClick = onSave,
                        accent = c.secondary,
                        modifier = Modifier.weight(0.6f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonalityEditorTab(
    loadModels: suspend () -> List<com.example.core.network.AiModelDescriptor>,
    identity: SingulusIdentity,
    isSaving: Boolean,
    onChange: (SingulusIdentity) -> Unit,
    onSave: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var traitsText by remember(identity.id) { mutableStateOf(identity.traits.joinToString(", ")) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Identidad y Personality Engine", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                com.example.core.ui.OrbitModelPicker(identity.openRouterModelId, { onChange(identity.copy(openRouterModelId = it)) }, loadModels, textOnly = true, enabled = !isSaving)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = identity.name, onValueChange = { onChange(identity.copy(name = it)) }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.archetype, onValueChange = { onChange(identity.copy(archetype = it)) }, label = { Text("Identidad / Arquetipo") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.bio, onValueChange = { onChange(identity.copy(bio = it)) }, label = { Text("Biografía") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.backstory, onValueChange = { onChange(identity.copy(backstory = it)) }, label = { Text("Trasfondo ficticio e historia") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = traitsText,
                    onValueChange = {
                        traitsText = it
                        onChange(identity.copy(traits = it.split(",").map { t -> t.trim() }.filter { t -> t.isNotBlank() }))
                    },
                    label = { Text("Rasgos (separados por coma)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.temperament, onValueChange = { onChange(identity.copy(temperament = it)) }, label = { Text("Temperamento") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.humorStyle, onValueChange = { onChange(identity.copy(humorStyle = it)) }, label = { Text("Humor") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.values, onValueChange = { onChange(identity.copy(values = it)) }, label = { Text("Valores") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.interests, onValueChange = { onChange(identity.copy(interests = it)) }, label = { Text("Intereses") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.communicationStyle, onValueChange = { onChange(identity.copy(communicationStyle = it)) }, label = { Text("Estilo de comunicación") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.vocabularyStyle, onValueChange = { onChange(identity.copy(vocabularyStyle = it)) }, label = { Text("Vocabulario") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.language, onValueChange = { onChange(identity.copy(language = it)) }, label = { Text("Idioma") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.relationships, onValueChange = { onChange(identity.copy(relationships = it)) }, label = { Text("Relaciones") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.goals, onValueChange = { onChange(identity.copy(goals = it)) }, label = { Text("Objetivos") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = identity.boundaries, onValueChange = { onChange(identity.copy(boundaries = it)) }, label = { Text("Límites definidos") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OrbitActionButton(
                    text = if (isSaving) "Guardando..." else "Guardar Identidad",
                    icon = Icons.Default.Save,
                    enabled = identity.name.isNotBlank() && !isSaving,
                    onClick = onSave,
                    accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun IsolatedMemoriesTab(
    identity: SingulusIdentity?,
    memories: List<SingulusMemory>,
    onAddMemory: (String, Int) -> Unit,
    onUpdateMemory: (String, String, Int) -> Unit,
    onDeleteMemory: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var memoryText by rememberSaveable { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<SingulusMemory?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var editImportance by remember { mutableIntStateOf(3) }

    if (identity == null || identity.id.isBlank()) {
        OrbitPanel(modifier = modifier) {
            Text("Guarda o selecciona una identidad para administrar sus memorias aisladas.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        }
        return
    }

    val coreMemories = memories.filter { it.kind == "memory" }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Psychology, contentDescription = null, tint = accent)
                    Text("Memoria individual aislada de ${identity.name}", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ninguna otra identidad de Singulus puede leer o heredar estos recuerdos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = memoryText,
                    onValueChange = { memoryText = it },
                    placeholder = "Ej: Recuerda que prefiere tipografía suiza y sintetizadores Juno-60",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OrbitActionButton(
                    text = "Guardar recuerdo en ${identity.name}",
                    onClick = {
                        val txt = memoryText
                        memoryText = ""
                        onAddMemory(txt, 4)
                    },
                    enabled = memoryText.isNotBlank(),
                    accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(coreMemories, key = { it.id }) { mem ->
            OrbitPanel(contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "IMPORTANCIA ${mem.importance}/5",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    }
                    IconButton(
                        onClick = {
                            editingMemory = mem
                            editDraft = mem.content
                            editImportance = mem.importance.toInt().coerceIn(1, 5)
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar recuerdo", tint = accent)
                    }
                    IconButton(
                        onClick = { onDeleteMemory(mem.id) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Borrar recuerdo", tint = c.textSecondary)
                    }
                }
            }
        }
    }

    editingMemory?.let { mem ->
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            containerColor = c.surfaceOpaque,
            title = { Text("Editar recuerdo aislado", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitAdaptiveTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        placeholder = "Contenido del recuerdo...",
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                    Text("Importancia:", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { level ->
                            OrbitFilterChip(
                                selected = editImportance == level,
                                onClick = { editImportance = level },
                                label = "$level",
                                accent = accent
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editDraft.isNotBlank()) {
                            onUpdateMemory(mem.id, editDraft, editImportance)
                        }
                        editingMemory = null
                    }
                ) {
                    Text("Guardar", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}
