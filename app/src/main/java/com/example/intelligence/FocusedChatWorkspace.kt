package com.example.intelligence

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.atelier.AestheticFrameBarLabel
import com.example.atelier.AestheticFrameStyle
import com.example.atelier.AestheticOrnamentStyle
import com.example.atelier.AestheticPackage
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.MotionStyle
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.OrbitSwooshMark
import com.example.atelier.aestheticBorderStroke
import com.example.atelier.buttonShape
import com.example.atelier.cardShape
import com.example.atelier.chipShape
import com.example.atelier.drawAestheticFrameSurface
import com.example.atelier.effectiveHardShadowDp
import com.example.atelier.extraBottomPaddingDp
import com.example.atelier.extraTopPaddingDp
import com.example.core.ai.DocumentAttachmentHelper
import com.example.core.ai.OrbitDocumentAttachment
import com.example.core.firebase.IntelligenceConversation
import com.example.core.firebase.IntelligenceMessage
import com.example.core.local.SmartMemoryConfig
import com.example.customization.IntelligencePillarSettings
import com.example.customization.LocalOrbitProfile
import com.example.customization.VisualMaterialType
import com.example.customization.angledLinearBrush
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusedChatWorkspace(
    uiState: IntelligenceUiState,
    settings: IntelligencePillarSettings,
    messages: List<IntelligenceMessage>,
    smartMemoryCount: Int,
    smartMemoryConfig: SmartMemoryConfig,
    composerText: String,
    onComposerChange: (String) -> Unit,
    onAttachImage: () -> Unit,
    onRemoveImage: (Int) -> Unit,
    onAttachDocument: () -> Unit,
    onRemoveDocument: (Int) -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateLast: () -> Unit,
    onRetryLastFailed: () -> Unit,
    onPickModel: () -> Unit,
    onNewChat: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAtelier: () -> Unit,
    onOpenMemoryAndPrompt: () -> Unit,
    onDismissMemoryEvent: () -> Unit,
    onOpenCodeMode: () -> Unit,
    onOpenLabMode: () -> Unit,
    onOpenWorkflows: () -> Unit = {},
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
    onTemporaryChat: () -> Unit = {},
    onTitleSettings: () -> Unit = {},
    onBranchMessage: (String) -> Unit = {},
    pendingDeletionIds: Set<String> = emptySet(),
    onUndoDeletion: (String) -> Unit = {}
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val accent = aes.departmentAccents.intelligence
    val listState = rememberLazyListState()
    val sidePad = g.screenPaddingDp.coerceIn(10, 24).dp

    // Do not restart an animated scroll for every streamed token or pull readers away from history.
    LaunchedEffect(uiState.activeConversationId) {
        val total = messages.size + if (uiState.isGenerating) 1 else 0
        if (total > 0) listState.scrollToItem(total - 1)
    }
    LaunchedEffect(messages.size, uiState.isGenerating) {
        val total = messages.size + if (uiState.isGenerating) 1 else 0
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (total > 0 && lastVisible >= total - 2) listState.animateScrollToItem(total - 1)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = sidePad)
    ) {
        Spacer(Modifier.height(6.dp))

        ConversationUndoBanner(pendingDeletionIds, onUndoDeletion)

        // Slim aesthetic header bar — keeps focus on conversation & aesthetic atmosphere
        FocusedChatHeader(
            aestheticName = aes.name,
            modelName = uiState.selectedModel.name,
            smartMemoryCount = smartMemoryCount,
            hasGlobalPrompt = smartMemoryConfig.globalPromptEnabled && smartMemoryConfig.globalPrompt.isNotBlank(),
            autoMemoryEnabled = smartMemoryConfig.autoMemoryEnabled,
            accent = accent,
            onPickModel = onPickModel,
            onNewChat = onNewChat,
            onOpenHistory = onOpenHistory,
            onOpenAtelier = onOpenAtelier,
            onOpenMemoryAndPrompt = onOpenMemoryAndPrompt,
            onOpenCodeMode = onOpenCodeMode,
            onOpenLabMode = onOpenLabMode,
            onOpenWorkflows = onOpenWorkflows
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = if (uiState.temporaryChat) onNewChat else onTemporaryChat, enabled = !uiState.isGenerating) { Text(if (uiState.temporaryChat) "Salir del chat temporal" else "Chat temporal") }
            if (!uiState.temporaryChat) TextButton(onClick = onTitleSettings) { Text("Títulos IA") }
            else Text("Sin historial ni memoria", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
        }
        var showUsage by remember { mutableStateOf(false) }
        val usage = messages.filter { it.role == "assistant" && it.usageTokens > 0 }.groupBy { it.modelId }
        if (usage.isNotEmpty()) {
            TextButton(onClick = { showUsage = !showUsage }) { Text(if (showUsage) "Ocultar consumo" else "Consumo por modelo") }
            if (showUsage) usage.forEach { (id, turns) -> Text("$id · ${turns.sumOf { it.usageTokens }} tokens · USD ${"%.5f".format(turns.sumOf { it.usageCostUsd })}", style = MaterialTheme.typography.labelSmall) }
        }

        SmartMemoryEventBanner(
            event = uiState.lastMemoryEvent,
            accent = accent,
            onInspect = onOpenMemoryAndPrompt,
            onDismiss = onDismissMemoryEvent,
            modifier = Modifier.padding(top = 6.dp)
        )

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.lastFailedPrompt != null) {
                        TextButton(onClick = onRetryLastFailed) {
                            Text("Reintentar", color = accent)
                        }
                    }
                    IconButton(onClick = onClearError) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar error", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Open, breathable chat canvas where the active aesthetic shines
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((g.itemGapDp.coerceIn(8, 18)).dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 14.dp)
        ) {
            if (messages.isEmpty() && !uiState.isGenerating) {
                item(key = "focused_greeting") {
                    AestheticChatGreeting(
                        aesthetic = aes,
                        modelName = uiState.selectedModel.name,
                        accent = accent,
                        onSelectStarter = onComposerChange,
                        onOpenAtelier = onOpenAtelier
                    )
                }
            }

            itemsIndexed(
                items = messages,
                key = { index, msg -> msg.id.ifBlank { "${index}_${msg.role}_${msg.content.hashCode()}" } }
            ) { index, msg ->
                val isLastAssistant = index == messages.lastIndex && msg.role != "user" && !uiState.isGenerating
                AestheticChatMessageItem(
                    message = msg,
                    chatLayout = settings.chatLayout,
                    accent = accent,
                    showRegenerate = isLastAssistant,
                    onRegenerate = onRegenerateLast,
                    onEditPrompt = { onBranchMessage(msg.id) }
                )
                if (msg.role == "assistant" && msg.modelId.isNotBlank()) {
                    Text(
                        msg.modelId,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                    )
                }
            }

            if (uiState.isGenerating) {
                item(key = "streaming_bubble") {
                    Column {
                    if (uiState.reasoningText.isNotBlank()) {
                        var showReasoning by remember { mutableStateOf(false) }
                        TextButton(onClick = { showReasoning = !showReasoning }) { Text(if (showReasoning) "Ocultar razonamiento" else "Ver razonamiento del modelo") }
                        if (showReasoning) Text(uiState.reasoningText, style = MaterialTheme.typography.bodySmall)
                    }
                    AestheticStreamingBubble(
                        streamingText = uiState.streamingText,
                        statusText = uiState.pipelineStatus ?: "Pensando...",
                        modelName = uiState.selectedModel.name,
                        accent = accent
                    )
                    }
                }
            }
        }

        // Attached images & documents preview strip
        AnimatedVisibility(visible = uiState.attachedImages.isNotEmpty() || uiState.attachedDocuments.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.attachedDocuments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.attachedDocuments.forEachIndexed { idx, doc ->
                            AttachedDocumentChip(
                                doc = doc,
                                accent = accent,
                                onRemove = { onRemoveDocument(idx) }
                            )
                        }
                    }
                }
                if (uiState.attachedImages.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.attachedImages.forEachIndexed { idx, bmp ->
                            Box(modifier = Modifier.size(56.dp)) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Imagen adjunta",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(aes.chipShape())
                                        .border(1.2.dp, accent, aes.chipShape())
                                )
                                IconButton(
                                    onClick = { onRemoveImage(idx) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(22.dp)
                                        .background(c.background.copy(alpha = 0.78f), CircleShape)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Quitar imagen",
                                        tint = c.textPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Aesthetic floating chat composer
        FocusedChatComposer(
            value = composerText,
            onValueChange = onComposerChange,
            supportsVision = uiState.selectedModel.supportsVision,
            hasAttachments = uiState.attachedImages.isNotEmpty() || uiState.attachedDocuments.isNotEmpty(),
            isGenerating = uiState.isGenerating,
            accent = accent,
            onAttachImage = onAttachImage,
            onAttachDocument = onAttachDocument,
            onSend = onSend,
            onStopGeneration = onStopGeneration
        )

        Spacer(Modifier.height(6.dp))
    }
}

@Composable
internal fun AttachedDocumentChip(
    doc: OrbitDocumentAttachment,
    accent: Color,
    onRemove: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(aes.chipShape())
            .background(c.surfaceElevated.copy(alpha = 0.92f))
            .border(1.dp, accent.copy(alpha = 0.72f), aes.chipShape())
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("intelligence_attached_document_chip")
    ) {
        Icon(
            Icons.Default.Description,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.widthIn(max = 170.dp)) {
            Text(
                text = doc.fileName,
                style = MaterialTheme.typography.labelMedium,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${doc.extensionLabel} · ${DocumentAttachmentHelper.formatHumanSize(doc.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = accent,
                maxLines = 1
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .size(28.dp)
                .testTag("intelligence_remove_document_button")
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Quitar documento ${doc.fileName}",
                tint = c.textSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun FocusedChatHeader(
    aestheticName: String,
    modelName: String,
    smartMemoryCount: Int,
    hasGlobalPrompt: Boolean,
    autoMemoryEnabled: Boolean,
    accent: Color,
    onPickModel: () -> Unit,
    onNewChat: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAtelier: () -> Unit,
    onOpenMemoryAndPrompt: () -> Unit,
    onOpenCodeMode: () -> Unit,
    onOpenLabMode: () -> Unit,
    onOpenWorkflows: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors

    OrbitPanel(
        accentColor = accent,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        frameLabel = "ORBIT_CHAT.EXE",
        compactFrame = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Model switcher pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(aes.chipShape())
                        .background(accent.copy(alpha = if (c.isDark) 0.16f else 0.12f))
                        .border(
                            width = g.borderWidthDp.coerceIn(0.8f, 1.8f).dp,
                            color = accent.copy(alpha = 0.45f),
                            shape = aes.chipShape()
                        )
                        .clickable(role = Role.Button, onClick = onPickModel)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("intelligence_model_selector")
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (aes.typography.uppercaseHeaders) aestheticName.uppercase() else aestheticName,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Cambiar modelo",
                        tint = c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = onOpenAtelier,
                    modifier = Modifier.testTag("focused_chat_atelier_button")
                ) {
                    Icon(
                        Icons.Default.Palette,
                        contentDescription = "Cambiar estética en Atelier",
                        tint = c.secondary
                    )
                }

                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("focused_chat_history_button")
                ) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = "Conversaciones guardadas",
                        tint = c.textPrimary
                    )
                }

                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("intelligence_new_chat_button")
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Nueva conversación",
                        tint = accent
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(aes.chipShape())
                        .background(accent.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.5f), aes.chipShape())
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (aes.typography.uppercaseHeaders) "CHAT" else "Chat",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(aes.chipShape())
                        .background(c.surfaceElevated.copy(alpha = 0.72f))
                        .border(1.dp, c.border.copy(alpha = 0.65f), aes.chipShape())
                        .clickable(role = Role.Button, onClick = onOpenCodeMode)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("focused_chat_open_code_button")
                ) {
                    Icon(
                        Icons.Default.Code,
                        contentDescription = "Abrir Code Studio",
                        tint = c.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (aes.typography.uppercaseHeaders) "CODE STUDIO" else "Code Studio",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textPrimary
                    )
                }

                TextButton(
                    onClick = onOpenWorkflows,
                    modifier = Modifier.testTag("focused_chat_open_workflows_button")
                ) { Text("Workflows", color = c.textPrimary) }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(aes.chipShape())
                        .background(c.surfaceElevated.copy(alpha = 0.72f))
                        .border(1.dp, c.border.copy(alpha = 0.65f), aes.chipShape())
                        .clickable(role = Role.Button, onClick = onOpenLabMode)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("focused_chat_open_lab_button")
                ) {
                    Icon(
                        Icons.Default.Science,
                        contentDescription = "Abrir modo Laboratorio",
                        tint = c.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (aes.typography.uppercaseHeaders) "LAB" else "Lab",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(aes.chipShape())
                        .background(
                            if (autoMemoryEnabled || hasGlobalPrompt) {
                                c.secondary.copy(alpha = if (c.isDark) 0.18f else 0.12f)
                            } else {
                                c.surfaceElevated.copy(alpha = 0.72f)
                            }
                        )
                        .border(
                            1.dp,
                            if (hasGlobalPrompt) c.secondary.copy(alpha = 0.65f) else c.border.copy(alpha = 0.65f),
                            aes.chipShape()
                        )
                        .clickable(role = Role.Button, onClick = onOpenMemoryAndPrompt)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("focused_chat_open_memory_button")
                ) {
                    Icon(
                        Icons.Default.Psychology,
                        contentDescription = "Abrir Memoria inteligente y Prompt Global",
                        tint = if (autoMemoryEnabled || hasGlobalPrompt) c.secondary else c.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    val memLabel = buildString {
                        append("Memoria")
                        if (smartMemoryCount > 0) append(" ($smartMemoryCount)")
                        if (hasGlobalPrompt) append(" · Global")
                    }
                    Text(
                        text = if (aes.typography.uppercaseHeaders) memLabel.uppercase() else memLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AestheticChatGreeting(
    aesthetic: AestheticPackage,
    modelName: String,
    accent: Color,
    onSelectStarter: (String) -> Unit,
    onOpenAtelier: () -> Unit
) {
    val g = LocalOrbitProfile.current.global
    val c = aesthetic.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aesthetic.frameStyle

    val moodSubtitle = when (effectiveFrame) {
        AestheticFrameStyle.AERO_AQUA_GLASS -> "Charla cristalina y serena en cápsulas Aero."
        AestheticFrameStyle.METRO_VECTOR_POP -> "Energía pop 2008 · conversación viva y directa."
        AestheticFrameStyle.KITSCH_DINER_CHROME -> "Diner mid-century · ideas con chispa retro."
        AestheticFrameStyle.GLITTER_Y2K_BLING -> "Brillo Y2K · espacio creativo sin filtros."
        AestheticFrameStyle.LOMO_FILM_STRIP -> "Carrete 35mm · diálogo cálido en negativo."
        AestheticFrameStyle.RETRO_OS_BEVEL -> "Ventana Retro OS · conversación estilo escritorio clásico."
        AestheticFrameStyle.BRUTALIST_INK_BLOCK -> "Línea directa · tipografía e ideas sin adornos."
        AestheticFrameStyle.CLEAN -> "Espacio tranquilo para pensar, escribir y conversar."
    }

    val starters = listOf(
        "Charlemos un rato sobre una idea nueva",
        "Ayúdame a redactar un mensaje claro y natural",
        "Explícame un tema complejo de forma sencilla"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .padding(top = 14.dp, bottom = 8.dp, start = 6.dp, end = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AestheticEmblemMedallion(
            ornament = g.ornamentStyle,
            accent = accent,
            secondary = c.secondary,
            tertiary = c.tertiary,
            border = c.border,
            isDark = c.isDark
        )

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .clip(aesthetic.chipShape())
                .background(c.background.copy(alpha = if (c.isDark) 0.56f else 0.82f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (aesthetic.typography.uppercaseHeaders) {
                    "CHAT EN ${aesthetic.name.uppercase()}"
                } else {
                    "Chat en ${aesthetic.name}"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = c.textPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = moodSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(aesthetic.chipShape())
                .background(c.surfaceElevated.copy(alpha = if (c.isDark) 0.72f else 0.90f))
                .border(1.dp, accent.copy(alpha = 0.55f), aesthetic.chipShape())
                .clickable(role = Role.Button, onClick = onOpenAtelier)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "$modelName · ${aesthetic.era}",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            starters.forEach { prompt ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(aesthetic.chipShape())
                        .background(c.surfaceElevated.copy(alpha = if (c.isDark) 0.72f else 0.90f))
                        .border(
                            width = g.borderWidthDp.coerceIn(0.8f, 1.8f).dp,
                            color = c.border.copy(alpha = g.borderAlpha.coerceAtLeast(0.45f)),
                            shape = aesthetic.chipShape()
                        )
                        .clickable(role = Role.Button) { onSelectStarter(prompt) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AestheticEmblemMedallion(
    ornament: AestheticOrnamentStyle,
    accent: Color,
    secondary: Color,
    tertiary: Color,
    border: Color,
    isDark: Boolean
) {
    val aes = LocalOrbitAesthetic.current
    val shape = if (aes.shapes.cardCornerDp <= 4 || aes.shapes.cutCorners) {
        aes.chipShape()
    } else {
        CircleShape
    }

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.24f), secondary.copy(alpha = 0.20f))
                )
            )
            .border(1.5.dp, accent.copy(alpha = 0.65f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (ornament) {
                AestheticOrnamentStyle.AERO_ORBS -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.72f), accent.copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(w * 0.32f, h * 0.28f),
                            radius = w * 0.55f
                        )
                    )
                    drawCircle(Color.White.copy(alpha = 0.65f), w * 0.14f, Offset(w * 0.72f, h * 0.28f), style = Stroke(2f))
                }
                AestheticOrnamentStyle.METRO_ARCS -> {
                    drawCircle(secondary.copy(alpha = 0.55f), w * 0.36f, center, style = Stroke(3.2f))
                    drawCircle(Color(0xFFFFC700).copy(alpha = 0.75f), w * 0.24f, center, style = Stroke(2.6f))
                }
                AestheticOrnamentStyle.ATOMIC_STARBURST -> {
                    for (i in 0 until 8) {
                        val rad = Math.toRadians(i * 45.0)
                        val r = if (i % 2 == 0) w * 0.38f else w * 0.22f
                        drawLine(
                            color = accent.copy(alpha = 0.7f),
                            start = center,
                            end = Offset(center.x + (cos(rad) * r).toFloat(), center.y + (sin(rad) * r).toFloat()),
                            strokeWidth = 2.4f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                AestheticOrnamentStyle.GLITTER_SPARKLES -> {
                    val r = w * 0.34f
                    val star = Path().apply {
                        moveTo(center.x, center.y - r)
                        lineTo(center.x + r * 0.24f, center.y - r * 0.24f)
                        lineTo(center.x + r, center.y)
                        lineTo(center.x + r * 0.24f, center.y + r * 0.24f)
                        lineTo(center.x, center.y + r)
                        lineTo(center.x - r * 0.24f, center.y + r * 0.24f)
                        lineTo(center.x - r, center.y)
                        lineTo(center.x - r * 0.24f, center.y - r * 0.24f)
                        close()
                    }
                    drawPath(star, color = if (isDark) Color.White.copy(alpha = 0.75f) else secondary.copy(alpha = 0.65f))
                }
                AestheticOrnamentStyle.LOMO_FILM_FRAME -> {
                    drawRect(
                        color = border.copy(alpha = 0.65f),
                        topLeft = Offset(8f, 10f),
                        size = Size(w - 16f, h - 20f),
                        style = Stroke(2.2f)
                    )
                    drawCircle(accent.copy(alpha = 0.55f), w * 0.22f, Offset(w * 0.72f, h * 0.30f))
                }
                AestheticOrnamentStyle.VAPOR_CRT_BADGE -> {
                    drawRect(
                        brush = Brush.horizontalGradient(listOf(accent, secondary)),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, 12f)
                    )
                }
                AestheticOrnamentStyle.NONE -> {
                    drawCircle(tertiary.copy(alpha = 0.28f), w * 0.36f, center, style = Stroke(2f))
                }
            }
        }
        OrbitSwooshMark(
            tint = if (isDark) Color.White else accent,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun AestheticChatMessageItem(
    message: IntelligenceMessage,
    chatLayout: String,
    accent: Color,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onEditPrompt: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val isUser = message.role == "user"
    val uriHandler = LocalUriHandler.current
    val sources = remember(message.sourcesJson) { parseMessageSources(message.sourcesJson) }
    val shadowOffset = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)

    when (chatLayout) {
        "TERMINAL" -> {
            val termShape = when (effectiveFrame) {
                AestheticFrameStyle.BRUTALIST_INK_BLOCK,
                AestheticFrameStyle.RETRO_OS_BEVEL,
                AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
                else -> aes.cardShape()
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                if (shadowOffset > 0) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(x = shadowOffset.dp, y = shadowOffset.dp)
                            .background(c.border, termShape)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(termShape)
                        .drawBehind {
                            drawAestheticFrameSurface(
                                frameStyle = effectiveFrame,
                                colors = if (isUser) c.copy(surfaceHex = c.primaryHex, surfaceElevatedHex = c.secondaryHex) else c,
                                global = g,
                                accent = accent,
                                compact = true
                            )
                        }
                        .aestheticBorderStroke(effectiveFrame, c, g, if (isUser) accent else c.border, termShape)
                        .padding(horizontal = 13.dp, vertical = 12.dp)
                        .padding(top = effectiveFrame.extraTopPaddingDp(true), bottom = effectiveFrame.extraBottomPaddingDp(true))
                ) {
                    Text(
                        text = if (isUser) "TÚ >_" else "${message.modelId.ifBlank { "ORBIT" }.uppercase()} //",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) c.onPrimary else accent
                    )
                    Spacer(Modifier.height(5.dp))
                    OrbitMarkdownText(
                        markdown = message.content,
                        textColor = if (isUser) c.onPrimary else c.textPrimary,
                        accentColor = if (isUser) c.onPrimary else accent
                    )
                    InlineChatSources(sources = sources, linkColor = if (isUser) c.onPrimary else c.primary, onOpenUrl = { url ->
                        runCatching { uriHandler.openUri(url) }
                    })
                    ChatMessageActionRow(
                        content = message.content,
                        accentColor = if (isUser) c.onPrimary else accent,
                        isUser = isUser,
                        showRegenerate = showRegenerate,
                        onRegenerate = onRegenerate,
                        onEditPrompt = onEditPrompt
                    )
                }
            }
        }

        "EDITORIAL" -> {
            val edShape = when (effectiveFrame) {
                AestheticFrameStyle.BRUTALIST_INK_BLOCK,
                AestheticFrameStyle.RETRO_OS_BEVEL,
                AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
                else -> aes.cardShape()
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .then(if (isUser) Modifier.padding(start = 42.dp) else Modifier.padding(end = 24.dp))
                        .fillMaxWidth()
                ) {
                    if (shadowOffset > 0) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(x = shadowOffset.dp, y = shadowOffset.dp)
                                .background(c.border, edShape)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(edShape)
                            .drawBehind {
                                drawAestheticFrameSurface(
                                    frameStyle = effectiveFrame,
                                    colors = if (isUser) c.copy(surfaceHex = c.primaryHex, surfaceElevatedHex = c.secondaryHex) else c,
                                    global = g,
                                    accent = accent,
                                    compact = true
                                )
                            }
                            .aestheticBorderStroke(effectiveFrame, c, g, accent, edShape)
                            .padding(horizontal = 15.dp, vertical = 12.dp)
                            .padding(top = effectiveFrame.extraTopPaddingDp(true), bottom = effectiveFrame.extraBottomPaddingDp(true))
                    ) {
                        Text(
                            text = if (isUser) {
                                if (aes.typography.uppercaseHeaders) "TÚ" else "Tú"
                            } else {
                                val label = message.modelId.ifBlank { "ORBIT" }
                                if (aes.typography.uppercaseHeaders) label.uppercase() else label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) c.onPrimary else accent
                        )
                        Spacer(Modifier.height(4.dp))
                        OrbitMarkdownText(
                            markdown = message.content,
                            textColor = if (isUser) c.onPrimary else c.textPrimary,
                            accentColor = if (isUser) c.onPrimary else accent
                        )
                        InlineChatSources(sources = sources, linkColor = if (isUser) c.onPrimary else c.primary, onOpenUrl = { url ->
                            runCatching { uriHandler.openUri(url) }
                        })
                        ChatMessageActionRow(
                            content = message.content,
                            accentColor = if (isUser) c.onPrimary else accent,
                            isUser = isUser,
                            showRegenerate = showRegenerate,
                            onRegenerate = onRegenerate,
                            onEditPrompt = onEditPrompt
                        )
                    }
                }
            }
        }

        else -> {
            // Aesthetic sculpted conversation windows & bubbles per AestheticFrameStyle
            val corner = g.cardCornerDp.coerceIn(0, 32)
            val tailCorner = (corner / 4).coerceAtLeast(2)
            val forceSquare = effectiveFrame == AestheticFrameStyle.BRUTALIST_INK_BLOCK ||
                effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL ||
                effectiveFrame == AestheticFrameStyle.LOMO_FILM_STRIP

            val bubbleShape: Shape = when {
                forceSquare -> RoundedCornerShape(0.dp)
                g.cutCorners -> CutCornerShape(corner.dp)
                corner <= 4 -> RoundedCornerShape(corner.dp)
                isUser -> RoundedCornerShape(
                    topStart = corner.dp,
                    topEnd = corner.dp,
                    bottomStart = corner.dp,
                    bottomEnd = tailCorner.dp
                )
                else -> RoundedCornerShape(
                    topStart = tailCorner.dp,
                    topEnd = corner.dp,
                    bottomStart = corner.dp,
                    bottomEnd = corner.dp
                )
            }

            val userTextColor = c.onPrimary
            val bubblePalette = if (isUser) {
                c.copy(
                    surfaceHex = c.primaryHex,
                    surfaceElevatedHex = if (effectiveFrame == AestheticFrameStyle.AERO_AQUA_GLASS) c.tertiaryHex else c.primaryHex,
                    surfaceAlpha = 0.96f
                )
            } else c

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Bottom
            ) {
                if (!isUser) {
                    val avatarShape = if (forceSquare || g.cutCorners) RoundedCornerShape(0.dp) else CircleShape
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp, bottom = 2.dp)
                            .size(32.dp)
                            .clip(avatarShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.30f), c.secondary.copy(alpha = 0.24f))
                                )
                            )
                            .border(1.4.dp, accent.copy(alpha = 0.72f), avatarShape),
                        contentAlignment = Alignment.Center
                    ) {
                        OrbitSwooshMark(
                            tint = if (c.isDark) Color.White else accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .then(if (isUser) Modifier.padding(start = 46.dp) else Modifier.padding(end = 26.dp))
                        .widthIn(max = 520.dp)
                ) {
                    if (shadowOffset > 0) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(x = shadowOffset.dp, y = shadowOffset.dp)
                                .background(c.border, bubbleShape)
                        )
                    }

                    val hasWinBar = effectiveFrame == AestheticFrameStyle.RETRO_OS_BEVEL
                    val extraTop = if (hasWinBar) 0.dp else effectiveFrame.extraTopPaddingDp(true)
                    val extraBottom = effectiveFrame.extraBottomPaddingDp(true)

                    Column(
                        modifier = Modifier
                            .then(
                                if (g.shadowElevationDp > 0 && shadowOffset == 0) {
                                    Modifier.shadow((g.shadowElevationDp / 2).coerceAtLeast(2).dp, bubbleShape, clip = false)
                                } else Modifier
                            )
                            .clip(bubbleShape)
                            .drawBehind {
                                drawAestheticFrameSurface(
                                    frameStyle = effectiveFrame,
                                    colors = bubblePalette,
                                    global = g,
                                    accent = if (isUser) c.secondary else accent,
                                    compact = true
                                )
                            }
                            .aestheticBorderStroke(
                                frameStyle = effectiveFrame,
                                colors = c,
                                global = g,
                                accent = if (isUser) c.primary else accent,
                                shape = bubbleShape
                            )
                    ) {
                        if (hasWinBar) {
                            AestheticFrameBarLabel(
                                frameStyle = effectiveFrame,
                                label = if (isUser) "USER.MSG" else "${message.modelId.substringAfter('/').ifBlank { "ORBIT" }}.AI",
                                colors = c,
                                compact = true
                            )
                        }
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 15.dp, vertical = 11.dp)
                                .padding(top = extraTop, bottom = extraBottom)
                        ) {
                            if (!isUser && !hasWinBar && message.modelId.isNotBlank()) {
                                Text(
                                    text = if (aes.typography.uppercaseHeaders) {
                                        message.modelId.substringAfter('/').uppercase()
                                    } else {
                                        message.modelId.substringAfter('/')
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = accent
                                )
                                Spacer(Modifier.height(3.dp))
                            }

                            OrbitMarkdownText(
                                markdown = message.content,
                                textColor = if (isUser) userTextColor else c.textPrimary,
                                accentColor = if (isUser) userTextColor else accent
                            )

                            InlineChatSources(
                                sources = sources,
                                linkColor = if (isUser) userTextColor else c.primary,
                                onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } }
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (isUser) 0.dp else 38.dp),
                contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                ChatMessageActionRow(
                    content = message.content,
                    accentColor = accent,
                    isUser = isUser,
                    showRegenerate = showRegenerate,
                    onRegenerate = onRegenerate,
                    onEditPrompt = onEditPrompt
                )
            }
        }
    }
}

@Composable
private fun InlineChatSources(
    sources: List<com.example.core.network.TavilySource>,
    linkColor: Color,
    onOpenUrl: (String) -> Unit
) {
    if (sources.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        sources.take(5).forEachIndexed { idx, src ->
            OrbitFilterChip(
                selected = false,
                onClick = { if (src.url.startsWith("http")) onOpenUrl(src.url) },
                label = "[${idx + 1}] ${src.title.take(22)}",
                accent = linkColor
            )
        }
    }
}

@Composable
private fun AestheticStreamingBubble(
    streamingText: String,
    statusText: String,
    modelName: String,
    accent: Color
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors

    val inf = rememberInfiniteTransition(label = "chat_typing_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((650 / g.animationSpeedMultiplier.coerceIn(0.4f, 2f)).toInt().coerceIn(280, 1200)),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    OrbitPanel(
        accentColor = accent,
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp),
        modifier = Modifier
            .padding(end = 26.dp)
            .widthIn(max = 520.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = pulse))
            )
            Text(
                text = if (streamingText.isBlank()) statusText else modelName,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
        if (streamingText.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            OrbitMarkdownText(
                markdown = streamingText,
                textColor = c.textPrimary,
                accentColor = accent
            )
        }
    }
}

@Composable
private fun FocusedChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    supportsVision: Boolean,
    hasAttachments: Boolean,
    isGenerating: Boolean,
    accent: Color,
    onAttachImage: () -> Unit,
    onAttachDocument: () -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val g = LocalOrbitProfile.current.global
    val c = aes.colors
    val effectiveFrame = if (g.frameStyle != AestheticFrameStyle.CLEAN) g.frameStyle else aes.frameStyle
    val composerShape = when (effectiveFrame) {
        AestheticFrameStyle.BRUTALIST_INK_BLOCK,
        AestheticFrameStyle.RETRO_OS_BEVEL,
        AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
        AestheticFrameStyle.AERO_AQUA_GLASS,
        AestheticFrameStyle.GLITTER_Y2K_BLING -> RoundedCornerShape(26.dp)
        else -> if (g.cutCorners) {
            CutCornerShape(g.cardCornerDp.coerceIn(8, 22).dp)
        } else {
            RoundedCornerShape(g.cardCornerDp.coerceIn(4, 28).dp)
        }
    }

    val sendEnabled = (value.isNotBlank() || hasAttachments) && !isGenerating
    val actionEnabled = isGenerating || sendEnabled
    val sendInteraction = remember { MutableInteractionSource() }
    val sendPressed by sendInteraction.collectIsPressedAsState()
    val sendScale by animateFloatAsState(
        targetValue = if (sendEnabled && sendPressed) g.pressBounceScale else 1f,
        animationSpec = when (g.motionStyle) {
            MotionStyle.SPRING_SNAPPY -> spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            MotionStyle.FLUID_GLIDE -> tween(140)
            MotionStyle.STEPPED_CRISP -> tween(45)
        },
        label = "send_bounce"
    )
    val shadowOffset = effectiveFrame.effectiveHardShadowDp(aes.shapes.hardShadowOffsetDp)

    Box(modifier = Modifier.fillMaxWidth()) {
        if (shadowOffset > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset.dp, y = shadowOffset.dp)
                    .background(c.border, composerShape)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (g.shadowElevationDp > 0 && shadowOffset == 0) {
                        Modifier.shadow((g.shadowElevationDp / 2).coerceAtLeast(3).dp, composerShape, clip = false)
                    } else Modifier
                )
                .clip(composerShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            c.surfaceElevated.copy(alpha = g.surfaceAlpha.coerceAtLeast(0.84f)),
                            c.surfaceOpaque.copy(alpha = g.surfaceAlpha.coerceAtLeast(0.92f))
                        )
                    )
                )
                .aestheticBorderStroke(
                    frameStyle = effectiveFrame,
                    colors = c,
                    global = g,
                    accent = if (value.isNotBlank() || hasAttachments) accent else c.border,
                    shape = composerShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onAttachImage,
                enabled = supportsVision,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("intelligence_attach_image_button")
            ) {
                Icon(
                    Icons.Default.Image,
                    contentDescription = "Adjuntar imagen",
                    tint = if (supportsVision) accent else c.textSecondary.copy(alpha = 0.38f)
                )
            }

            IconButton(
                onClick = onAttachDocument,
                enabled = !isGenerating,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("intelligence_attach_document_button")
            ) {
                Icon(
                    Icons.Default.AttachFile,
                    contentDescription = "Adjuntar documento",
                    tint = if (!isGenerating) accent else c.textSecondary.copy(alpha = 0.38f)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp, max = 132.dp)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "Escribe algo para conversar...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.textSecondary.copy(alpha = 0.72f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(accent),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = { if (sendEnabled) onSend() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("intelligence_prompt_input")
                )
            }

            Box(
                modifier = Modifier
                    .graphicsLayer { scaleX = sendScale; scaleY = sendScale }
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(aes.buttonShape())
                    .background(
                        when {
                            isGenerating -> Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
                            )
                            sendEnabled -> Brush.linearGradient(listOf(accent, c.primary))
                            else -> Brush.linearGradient(listOf(c.border.copy(alpha = 0.35f), c.border.copy(alpha = 0.35f)))
                        }
                    )
                    .border(
                        width = if (g.materialType == VisualMaterialType.ACRYLIC_GLOSS && actionEnabled) 1.dp else 0.8.dp,
                        color = if (actionEnabled) Color.White.copy(alpha = 0.45f) else c.border.copy(alpha = 0.3f),
                        shape = aes.buttonShape()
                    )
                    .clickable(
                        interactionSource = sendInteraction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        enabled = actionEnabled,
                        role = Role.Button,
                        onClick = if (isGenerating) onStopGeneration else onSend
                    )
                    .testTag("intelligence_send_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isGenerating) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Detener generación",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar mensaje",
                        tint = if (sendEnabled) c.onPrimary else c.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FocusedChatHistoryDialog(
    conversations: List<IntelligenceConversation>,
    activeConversationId: String?,
    onSelect: (IntelligenceConversation) -> Unit,
    onRename: (String, String) -> Unit,
    onTogglePin: (IntelligenceConversation) -> Unit,
    onDelete: (String) -> Unit,
    onNewChat: () -> Unit,
    onDismiss: () -> Unit,
    onDuplicate: (IntelligenceConversation) -> Unit = {},
    pendingDeletionIds: Set<String> = emptySet(),
    onUndoDeletion: (String) -> Unit = {}
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.intelligence
    var query by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<IntelligenceConversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deletingConv by remember { mutableStateOf<IntelligenceConversation?>(null) }

    val filtered = remember(conversations, query) {
        val q = query.trim()
        if (q.isBlank()) conversations
        else conversations.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.lastMessagePreview.contains(q, ignoreCase = true) ||
                it.modelName.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Text(
                text = "Conversaciones (${conversations.size})",
                style = MaterialTheme.typography.titleLarge,
                color = c.textPrimary
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ConversationUndoBanner(pendingDeletionIds, onUndoDeletion)
                OrbitActionButton(
                    text = "Nueva conversación limpia",
                    icon = Icons.Default.Add,
                    accent = accent,
                    onClick = {
                        onNewChat()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    OrbitAdaptiveTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Buscar chats por título o tema...",
                        modifier = Modifier.weight(1f).testTag("history_search_input")
                    )
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda", tint = c.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = if (conversations.isEmpty()) {
                            "Tus chats aparecerán aquí automáticamente al conversar."
                        } else {
                            "Ninguna conversación coincide con \"$query\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            val isActive = conv.id == activeConversationId
                            OrbitPanel(
                                accentColor = if (isActive || conv.pinned) accent else null,
                                onClick = {
                                    onSelect(conv)
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (conv.pinned) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = "Fijado",
                                                    tint = accent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = conv.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = c.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${conv.modelName} · ${conv.messageCount} mensajes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent
                                        )
                                        if (conv.lastMessagePreview.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = conv.lastMessagePreview,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = c.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onTogglePin(conv) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Default.PushPin,
                                            contentDescription = if (conv.pinned) "Desfijar chat" else "Fijar chat",
                                            tint = if (conv.pinned) accent else c.textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            renamingConv = conv
                                            renameDraft = conv.title
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Renombrar conversación",
                                            tint = c.textSecondary
                                        )
                                    }
                                    Box {
                                        var showActions by remember(conv.id) { mutableStateOf(false) }
                                        IconButton(onClick = { showActions = true }) {
                                            Text("⋮", style = MaterialTheme.typography.titleLarge, color = c.textSecondary)
                                        }
                                        androidx.compose.material3.DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                                            androidx.compose.material3.DropdownMenuItem(text = { Text("Duplicar conversación") }, onClick = { showActions = false; onDuplicate(conv) })
                                        }
                                    }
                                    IconButton(
                                        onClick = { deletingConv = conv },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Eliminar conversación",
                                            tint = c.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = accent)
            }
        }
    )

    renamingConv?.let { conv ->
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            containerColor = c.surfaceOpaque,
            title = { Text("Renombrar conversación", color = c.textPrimary) },
            text = {
                OrbitAdaptiveTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    placeholder = "Título del chat...",
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameDraft.isNotBlank()) {
                            onRename(conv.id, renameDraft)
                        }
                        renamingConv = null
                    }
                ) {
                    Text("Guardar", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }

    deletingConv?.let { conv ->
        AlertDialog(
            onDismissRequest = { deletingConv = null },
            containerColor = c.surfaceOpaque,
            title = { Text("¿Eliminar conversación?", color = c.textPrimary) },
            text = {
                Text(
                    "Se eliminará \"${conv.title}\" y sus mensajes guardados. Esta acción no se puede deshacer.",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(conv.id)
                        deletingConv = null
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingConv = null }) {
                    Text("Cancelar", color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
internal fun ConversationUndoBanner(pendingIds: Set<String>, onUndo: (String) -> Unit) {
    AnimatedVisibility(visible = pendingIds.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Conversación eliminada", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { pendingIds.forEach(onUndo) }) { Text("Deshacer") }
        }
    }
}
