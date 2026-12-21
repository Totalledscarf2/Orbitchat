package com.example.intelligence

import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.buttonShape
import com.example.atelier.chipShape
import com.example.core.ai.DocumentAttachmentHelper
import com.example.core.firebase.SearchTokenLog
import com.example.core.network.SecretsConfig
import com.example.core.network.TavilySearchMode
import com.example.customization.IntelligencePillarSettings
import kotlinx.coroutines.launch

private enum class IntelligenceMode {
    FOCUSED_CHAT,
    CODE_STUDIO,
    WORKFLOWS,
    LAB
}

@Composable
fun IntelligenceScreen(
    viewModel: IntelligenceViewModel,
    codeStudioViewModel: CodeStudioViewModel,
    settings: IntelligencePillarSettings = IntelligencePillarSettings(),
    onOpenKeys: () -> Unit = {},
    onOpenAtelier: () -> Unit = {},
    onOpenCustomization: () -> Unit = {},
    modifier: Modifier = Modifier,
    workflowOwner: String = "guest"
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.intelligence

    val integrationStatus by SecretsConfig.statusFlow.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val allConversations by viewModel.conversations.collectAsStateWithLifecycle()
    val pendingDeletions by viewModel.pendingDeletions.collectAsStateWithLifecycle()
    val undoableDeletions by viewModel.undoableDeletions.collectAsStateWithLifecycle()
    val conversations = remember(allConversations, pendingDeletions) { allConversations.filterNot { it.id in pendingDeletions } }
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val models by viewModel.catalogModels.collectAsStateWithLifecycle()
    val searchLogs by viewModel.searchLogs.collectAsStateWithLifecycle()
    val smartMemories by viewModel.smartMemories.collectAsStateWithLifecycle()
    val smartMemoryConfig by viewModel.smartMemoryConfig.collectAsStateWithLifecycle()

    var activeMode by rememberSaveable { mutableStateOf(IntelligenceMode.FOCUSED_CHAT) }
    val atelierHandoff by codeStudioViewModel.atelierHandoff.collectAsStateWithLifecycle()
    LaunchedEffect(atelierHandoff?.id) {
        if (atelierHandoff != null) activeMode = IntelligenceMode.CODE_STUDIO
    }
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Chat, 1=ModelFinder, 2=Compare, 3=History
    var showModelCatalogSheet by remember { mutableStateOf(false) }
    var showG5 by remember { mutableStateOf(false) }
    var showAscension by remember { mutableStateOf(false) }
    val g5Settings by viewModel.g5Settings.collectAsStateWithLifecycle()
    val g5Round by viewModel.g5Round.collectAsStateWithLifecycle()
    val g5Message by viewModel.g5Message.collectAsStateWithLifecycle()
    val g5Revision by viewModel.g5Revision.collectAsStateWithLifecycle()
    var choosingG5Base by remember { mutableStateOf(false) }
    val g5Selection by viewModel.g5Selection.collectAsStateWithLifecycle()
    val g5Busy by viewModel.g5Busy.collectAsStateWithLifecycle()
    var showParamsSheet by remember { mutableStateOf(false) }
    var showTitleSettings by remember { mutableStateOf(false) }
    var showFocusedHistoryDialog by remember { mutableStateOf(false) }
    var showSmartMemoryDialog by remember { mutableStateOf(false) }
    var smartMemoryInitialTab by remember { mutableIntStateOf(0) }
    val composerDrafts by viewModel.composerDrafts.collectAsStateWithLifecycle()
    val composerText = composerDrafts[uiState.activeConversationId.orEmpty()].orEmpty()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current

    BackHandler(enabled = activeMode != IntelligenceMode.FOCUSED_CHAT) {
        activeTab = 0
        activeMode = IntelligenceMode.FOCUSED_CHAT
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val supportedDocMimeTypes = remember {
        arrayOf(
            "application/pdf",
            "text/*",
            "application/json",
            "application/xml",
            "application/javascript",
            "application/xhtml+xml"
        )
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.addImageAttachment(bmp)
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.readDocumentAttachment(context, uri)
                    .onSuccess { doc -> viewModel.addDocumentAttachment(doc) }
                    .onFailure { err ->
                        viewModel.showAttachmentError(
                            err.localizedMessage ?: "No se pudo adjuntar el documento."
                        )
                    }
            }
        }
    }

    when (activeMode) {
        IntelligenceMode.FOCUSED_CHAT -> {
            Column(modifier) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitActionButton(g5Selection?.let { "G5 · " + it.profile.name.take(15) } ?: "✦ Orbit G5", onClick = { showG5 = true },
                        enabled = !uiState.isGenerating && !g5Busy, accent = aes.departmentAccents.intelligence,
                        modifier = Modifier.weight(1f))
                    OrbitActionButton("Ascension", onClick = { viewModel.clearG5Message(); showAscension = true },
                        enabled = !uiState.isGenerating && !g5Busy, accent = aes.departmentAccents.intelligence,
                        modifier = Modifier.weight(1f))
                }

            FocusedChatWorkspace(
                uiState = uiState,
                settings = settings,
                messages = messages,
                smartMemoryCount = smartMemories.size,
                smartMemoryConfig = smartMemoryConfig,
                composerText = composerText,
                onComposerChange = viewModel::updateComposerDraft,
                onAttachImage = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = { viewModel.removeImageAttachment(it) },
                onAttachDocument = {
                    documentPicker.launch(supportedDocMimeTypes)
                },
                onRemoveDocument = { viewModel.removeDocumentAttachment(it) },
                onSend = {
                    val toSend = composerText
                    viewModel.updateComposerDraft("")
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    viewModel.sendMessage(toSend)
                },
                onStopGeneration = { viewModel.stopGeneration() },
                onRegenerateLast = { viewModel.regenerateLastResponse() },
                onRetryLastFailed = { viewModel.retryLastFailedMessage() },
                onPickModel = { showModelCatalogSheet = true },
                onNewChat = { viewModel.startNewConversation() },
                onTemporaryChat = viewModel::startTemporaryConversation,
                onTitleSettings = { showTitleSettings = true },
                onBranchMessage = { id -> viewModel.branchFromMessage(id) { viewModel.updateComposerDraft(it) } },
                onOpenHistory = { showFocusedHistoryDialog = true },
                onOpenAtelier = onOpenAtelier,
                onOpenMemoryAndPrompt = {
                    smartMemoryInitialTab = 0
                    showSmartMemoryDialog = true
                },
                onDismissMemoryEvent = { viewModel.dismissMemoryEvent() },
                onOpenCodeMode = { activeMode = IntelligenceMode.CODE_STUDIO },
                onOpenLabMode = { activeMode = IntelligenceMode.LAB },
                onOpenWorkflows = { activeMode = IntelligenceMode.WORKFLOWS },
                onClearError = { viewModel.clearError() },
                pendingDeletionIds = undoableDeletions,
                onUndoDeletion = viewModel::undoConversationDeletion,
                modifier = Modifier.weight(1f)
            )
            }
        }

        IntelligenceMode.CODE_STUDIO -> {
            CodeStudioScreen(
                viewModel = codeStudioViewModel,
                onRefreshCatalog = { viewModel.refreshOpenRouterCatalog(silent = false) },
                onOpenChat = { activeMode = IntelligenceMode.FOCUSED_CHAT },
                onOpenLab = { activeMode = IntelligenceMode.LAB },
                modifier = modifier
            )
        }

        IntelligenceMode.WORKFLOWS -> {
            androidx.compose.runtime.key(workflowOwner) {
                com.example.workflows.WorkflowsScreen(workflowOwner, { activeMode = IntelligenceMode.FOCUSED_CHAT }, modifier)
            }
        }

        IntelligenceMode.LAB -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(8.dp))
                OrbitDepartmentHeader(
                    title = "Intelligence Lab",
                    subtitle = "Model Finder, comparaciones lado a lado y comandos Tavily",
                    accent = accent,
                    badge = if (settings.showTokenBadge) {
                        "ORBIT AI · ${profile?.searchTokensRemaining ?: 60} TOKENS DE BÚSQUEDA"
                    } else {
                        "ORBIT AI · ${settings.chatLayout}"
                    },
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onOpenCustomization,
                                modifier = Modifier.testTag("intelligence_customize_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Personalizar Intelligence", tint = c.secondary)
                            }
                            IconButton(
                                onClick = { showParamsSheet = true },
                                modifier = Modifier.testTag("intelligence_params_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "Parámetros", tint = accent)
                            }
                            IconButton(
                                onClick = { viewModel.startNewConversation(); activeTab = 0 },
                                modifier = Modifier.testTag("intelligence_new_chat_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Nueva conversación", tint = accent)
                            }
                        }
                    }
                )

                Spacer(Modifier.height(10.dp))

                // Mode switcher pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrbitFilterChip(
                        selected = false,
                        onClick = { activeTab = 0; activeMode = IntelligenceMode.FOCUSED_CHAT },
                        label = "← Chat limpio",
                        accent = c.primary
                    )
                    OrbitFilterChip(
                        selected = false,
                        onClick = { activeMode = IntelligenceMode.CODE_STUDIO },
                        label = "Code Studio",
                        accent = c.secondary
                    )
                    OrbitFilterChip(
                        selected = false,
                        onClick = {
                            smartMemoryInitialTab = 0
                            showSmartMemoryDialog = true
                        },
                        label = "Memoria (${smartMemories.size})",
                        accent = c.secondary
                    )
                    listOf(
                        0 to "Chat Lab",
                        1 to "Model Finder",
                        2 to "Comparar",
                        3 to "Historial y Tokens"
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

        // Active model selector bar + integration notice
        OrbitPanel(
            accentColor = accent,
            onClick = { showModelCatalogSheet = true },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("intelligence_model_selector")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.selectedModel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val providerTag = if (uiState.selectedModel.provider == "openrouter") {
                        "OpenRouter · ${uiState.selectedModel.contextLength / 1000}k ctx"
                    } else {
                        "Firebase AI Logic · Multimodal nativo"
                    }
                    Text(
                        text = providerTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                if (settings.showModelCapabilities) {
                    Text(
                        text = if (uiState.selectedModel.supportsVision) "VISIÓN + TEXTO" else "SOLO TEXTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary
                    )
                }
            }
        }

        if (!integrationStatus.openRouterConfigured || !integrationStatus.tavilyConfigured) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("Llaves opcionales sin configurar: ")
                        val missing = mutableListOf<String>()
                        if (!integrationStatus.openRouterConfigured) missing.add("OpenRouter")
                        if (!integrationStatus.tavilyConfigured) missing.add("Tavily")
                        append(missing.joinToString(", "))
                        append(" (Gemini integrado activo).")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.secondary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onOpenKeys,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Ir a Llaves →", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    if (uiState.lastFailedPrompt != null) {
                        TextButton(onClick = { viewModel.retryLastFailedMessage() }) {
                            Text("Reintentar", color = accent)
                        }
                    }
                    IconButton(onClick = { viewModel.clearError() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar error", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

            when (activeTab) {
                0 -> ChatWorkspace(
                    uiState = uiState,
                    settings = settings,
                    messages = messages,
                    composerText = composerText,
                    onComposerChange = viewModel::updateComposerDraft,
                    onAttachImage = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRemoveImage = { viewModel.removeImageAttachment(it) },
                    onAttachDocument = {
                        documentPicker.launch(supportedDocMimeTypes)
                    },
                    onRemoveDocument = { viewModel.removeDocumentAttachment(it) },
                    onSend = {
                        val toSend = composerText
                        viewModel.updateComposerDraft("")
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        viewModel.sendMessage(toSend)
                    },
                    onStopGeneration = { viewModel.stopGeneration() },
                    onRegenerateLast = { viewModel.regenerateLastResponse() },
                    detectCommandPreview = viewModel::detectCommandPreview,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                1 -> ModelFinderTab(
                    uiState = uiState,
                    models = models,
                    onFind = viewModel::runModelFinder,
                    onSelectModel = { modelId ->
                        models.firstOrNull { it.id == modelId }?.let {
                            viewModel.selectModel(it)
                            activeTab = 0
                            activeMode = IntelligenceMode.FOCUSED_CHAT
                        }
                    },
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                2 -> ModelComparisonTab(
                    uiState = uiState,
                    models = models,
                    onPickCompareModel = viewModel::selectCompareModel,
                    onCompare = viewModel::compareModels,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                3 -> HistoryAndTokensTab(
                    conversations = conversations,
                    searchLogs = searchLogs,
                    remainingTokens = profile?.searchTokensRemaining ?: 60L,
                    showCostMetrics = settings.showCostMetrics,
                    onSelectConversation = { conv ->
                        viewModel.selectConversation(conv)
                        activeTab = 0
                        activeMode = IntelligenceMode.FOCUSED_CHAT
                    },
                    onBookmarkConversation = viewModel::bookmarkConversation,
                    onRenameConversation = viewModel::renameConversation,
                    onTogglePinConversation = viewModel::togglePinConversation,
                    onDeleteConversation = viewModel::deleteConversation,
                    pendingDeletionIds = undoableDeletions,
                    onUndoDeletion = viewModel::undoConversationDeletion,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    }

    if (showFocusedHistoryDialog) {
        FocusedChatHistoryDialog(
            conversations = conversations,
            activeConversationId = uiState.activeConversationId,
            onSelect = { conv ->
                viewModel.selectConversation(conv)
                activeTab = 0
            },
            onRename = viewModel::renameConversation,
            onTogglePin = viewModel::togglePinConversation,
            onDelete = viewModel::deleteConversation,
            onDuplicate = { conv -> viewModel.duplicateConversation(conv); showFocusedHistoryDialog = false },
            pendingDeletionIds = undoableDeletions,
            onUndoDeletion = viewModel::undoConversationDeletion,
            onNewChat = { viewModel.startNewConversation() },
            onDismiss = { showFocusedHistoryDialog = false }
        )
    }

    if (showAscension) {
        com.example.core.g5.G5AscensionDialog(
            settings = g5Settings, selection = g5Selection,
            versions = remember(g5Revision, g5Selection) { viewModel.g5Versions() },
            usage = remember(g5Revision) { viewModel.g5Usage() },
            round = g5Round, busy = g5Busy, message = g5Message,
            onDismiss = { showAscension = false; viewModel.clearG5Message() },
            onSave = viewModel::saveG5Behavior, onRun = viewModel::runG5Lab,
            onVote = viewModel::voteG5,
            onRestore = { instructions -> g5Selection?.let { viewModel.activateG5(it.profile, instructions) } },
            onImport = viewModel::importG5, onUseLocal = viewModel::useG5Local,
            onCancelLab = viewModel::cancelG5Lab
        )
    }
    if (showG5) {
        com.example.core.g5.G5Dialog(
            selection = g5Selection,
            profiles = remember(g5Revision) { viewModel.g5Profiles() },
            loadDraft = viewModel::loadG5Draft,
            baseName = uiState.selectedModel.name,
            busy = g5Busy,
            onDismiss = { showG5 = false },
            onApply = { profile, instructions ->
                viewModel.activateG5(profile, instructions)
                showG5 = false
            },
            onDisable = { viewModel.disableG5(); showG5 = false },
            onChooseBase = { choosingG5Base = true; showG5 = false; showModelCatalogSheet = true }
        )
    }

    if (showModelCatalogSheet) {
        com.example.core.ui.OrbitModelPicker(
            selectedId = uiState.selectedModel.id,
            onSelect = { id ->
                val chosen = id.ifBlank { builtInGeminiModels.first().id }
                if (choosingG5Base) viewModel.selectG5BaseId(chosen) else viewModel.selectModelId(chosen)
                choosingG5Base = false
                showModelCatalogSheet = false
            },
            loadModels = viewModel::loadChatModels,
            textOnly = true,
            enabled = !uiState.isGenerating,
            dialogOnly = true,
            onDismiss = { showModelCatalogSheet = false; choosingG5Base = false }
        )
    }

    if (showParamsSheet) {
        GenerationParamsDialog(
            temperature = uiState.temperature,
            maxTokens = uiState.maxTokens,
            autonomousSearch = uiState.autonomousSearchEnabled,
            onApply = { temp, maxT, auto ->
                viewModel.updateGenerationParams(temp, maxT, auto)
                showParamsSheet = false
            },
            onTitleSettings = { showParamsSheet = false; showTitleSettings = true },
            onDismiss = { showParamsSheet = false }
        )
    }

    if (showTitleSettings) {
        ConversationTitleSettingsDialog(
            enabled = uiState.smartTitlesEnabled,
            modelId = uiState.titleModelId,
            loadModels = viewModel::loadTitleModels,
            onApply = { enabled, id -> viewModel.saveTitleSettings(enabled, id); showTitleSettings = false },
            onDismiss = { showTitleSettings = false }
        )
    }

    if (showSmartMemoryDialog) {
        SmartMemoryAndPromptDialog(
            memories = smartMemories,
            config = smartMemoryConfig,
            initialTab = smartMemoryInitialTab,
            onToggleAutoMemory = viewModel::setAutoMemoryEnabled,
            onToggleUseMemory = viewModel::setUseMemoryInConversations,
            onAddManualMemory = viewModel::addManualMemory,
            onUpdateMemory = viewModel::updateSmartMemory,
            onTogglePin = viewModel::toggleMemoryPin,
            onDeleteMemory = viewModel::deleteSmartMemory,
            onClearAllMemories = viewModel::clearAllSmartMemories,
            onSaveGlobalPrompt = viewModel::saveGlobalPromptConfig,
            onDismiss = { showSmartMemoryDialog = false }
        )
    }
}

@Composable
private fun ChatWorkspace(
    uiState: IntelligenceUiState,
    settings: IntelligencePillarSettings,
    messages: List<com.example.core.firebase.IntelligenceMessage>,
    composerText: String,
    onComposerChange: (String) -> Unit,
    onAttachImage: () -> Unit,
    onRemoveImage: (Int) -> Unit,
    onAttachDocument: () -> Unit,
    onRemoveDocument: (Int) -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateLast: () -> Unit,
    detectCommandPreview: (String) -> Pair<TavilySearchMode?, String>,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val listState = rememberLazyListState()
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(messages.size, uiState.streamingText.length) {
        if (messages.isNotEmpty() || uiState.streamingText.isNotEmpty()) {
            listState.animateScrollToItem((messages.size).coerceAtLeast(0))
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Message feed
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            if (messages.isEmpty() && !uiState.isGenerating) {
                item {
                    OrbitPanel(accentColor = accent) {
                        Text("Comandos Tavily disponibles", style = MaterialTheme.typography.titleMedium, color = accent)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• @busca (1 token): búsqueda rápida y síntesis directa.\n" +
                                "• @exhaustivo (3 tokens): compara múltiples fuentes web.\n" +
                                "• @investigación (hasta 12 tokens): extracción profunda e informe estructurado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "@busca Tendencias de diseño UI 2026",
                                "@exhaustivo Compara modelos multimodales actuales",
                                "@investigación Evolución de estéticas digitales desde los 2000"
                            ).forEach { sample ->
                                OrbitFilterChip(
                                    selected = false,
                                    onClick = { onComposerChange(sample) },
                                    label = sample.take(28) + "...",
                                    accent = accent
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = messages,
                key = { index, it -> it.id.ifBlank { "${index}_${it.role}_${it.content.hashCode()}" } }
            ) { index, msg ->
                val isUser = msg.role == "user"
                val showRegenerate = index == messages.lastIndex && !isUser && !uiState.isGenerating
                val sources = remember(msg.sourcesJson) { parseMessageSources(msg.sourcesJson) }
                when (settings.chatLayout) {
                    "TERMINAL" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, (if (isUser) c.border else accent).copy(alpha = 0.65f))
                                .background(c.surface.copy(alpha = 0.55f))
                                .padding(12.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (isUser) "USER@ORBIT:~$" else "MODEL[${msg.modelId.ifBlank { "ORBIT" }}]>",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isUser) c.textSecondary else accent
                                )
                                if (settings.showTokenBadge && msg.searchMode != "none" && msg.searchTokensSpent > 0) {
                                    Text("-${msg.searchTokensSpent} TOK", style = MaterialTheme.typography.labelSmall, color = c.secondary)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            OrbitMarkdownText(
                                markdown = msg.content,
                                textColor = c.textPrimary,
                                accentColor = accent,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                            sources.take(6).forEachIndexed { idx, src ->
                                Text(
                                    text = "[${idx + 1}] ${src.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable {
                                        if (src.url.startsWith("http")) runCatching { uriHandler.openUri(src.url) }
                                    }.padding(vertical = 2.dp)
                                )
                            }
                            if (!isUser && msg.modelId.isNotBlank()) Text(msg.modelId, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            ChatMessageActionRow(
                                content = msg.content,
                                accentColor = accent,
                                isUser = isUser,
                                showRegenerate = showRegenerate,
                                onRegenerate = onRegenerateLast,
                                onEditPrompt = { onComposerChange(msg.content) }
                            )
                        }
                    }

                    "EDITORIAL" -> {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(
                                text = if (isUser) "CONSULTA" else msg.modelId.ifBlank { "ORBIT AI" }.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) c.textSecondary else accent
                            )
                            Spacer(Modifier.height(4.dp))
                            OrbitMarkdownText(
                                markdown = msg.content,
                                textColor = c.textPrimary,
                                accentColor = accent,
                                textStyle = if (isUser) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
                            )
                            if (sources.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                sources.take(6).forEachIndexed { idx, src ->
                                    Text(
                                        text = "[${idx + 1}] ${src.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable {
                                            if (src.url.startsWith("http")) runCatching { uriHandler.openUri(src.url) }
                                        }.padding(vertical = 2.dp)
                                    )
                                }
                            }
                            if (!isUser && msg.modelId.isNotBlank()) Text(msg.modelId, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            ChatMessageActionRow(
                                content = msg.content,
                                accentColor = accent,
                                isUser = isUser,
                                showRegenerate = showRegenerate,
                                onRegenerate = onRegenerateLast,
                                onEditPrompt = { onComposerChange(msg.content) }
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.4f)))
                        }
                    }

                    else -> {
                        OrbitPanel(
                            accentColor = if (isUser) c.border else accent,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isUser) "TÚ" else msg.modelId.ifBlank { "ORBIT AI" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) c.textSecondary else accent
                                )
                                if (settings.showTokenBadge && msg.searchMode != "none" && msg.searchTokensSpent > 0) {
                                    Text(
                                        text = "TAVILY ${msg.searchMode.uppercase()} · -${msg.searchTokensSpent} TOK",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.secondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OrbitMarkdownText(
                                markdown = msg.content,
                                textColor = c.textPrimary,
                                accentColor = accent
                            )
                            if (sources.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Fuentes consultadas:", style = MaterialTheme.typography.labelSmall, color = accent)
                                Spacer(Modifier.height(4.dp))
                                sources.take(6).forEachIndexed { idx, src ->
                                    Text(
                                        text = "[${idx + 1}] ${src.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clickable {
                                                if (src.url.startsWith("http")) runCatching { uriHandler.openUri(src.url) }
                                            }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                            if (!isUser && msg.modelId.isNotBlank()) Text(msg.modelId, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            ChatMessageActionRow(
                                content = msg.content,
                                accentColor = accent,
                                isUser = isUser,
                                showRegenerate = showRegenerate,
                                onRegenerate = onRegenerateLast,
                                onEditPrompt = { onComposerChange(msg.content) }
                            )
                        }
                    }
                }
            }

            if (uiState.isGenerating) {
                item {
                    OrbitPanel(accentColor = accent, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            Text(
                                text = uiState.pipelineStatus ?: "Generando...",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                        if (uiState.streamingText.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            OrbitMarkdownText(
                                markdown = uiState.streamingText,
                                textColor = c.textPrimary,
                                accentColor = accent
                            )
                        }
                    }
                }
            }
        }

        // Attached documents & images strips
        if (uiState.attachedDocuments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 6.dp),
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
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.attachedImages.forEachIndexed { idx, bmp ->
                    Box(modifier = Modifier.size(56.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Imagen adjunta",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(aes.chipShape()).border(1.dp, accent, aes.chipShape())
                        )
                        IconButton(
                            onClick = { onRemoveImage(idx) },
                            modifier = Modifier.align(Alignment.TopEnd).size(20.dp).background(c.background.copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Quitar imagen", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // Pre-send Tavily cost preview badge
        val (detectedMode, _) = detectCommandPreview(composerText)
        if (detectedMode != null) {
            val costText = if (detectedMode == TavilySearchMode.INVESTIGACION) {
                "Costo estimado Tavily ${detectedMode.command}: 4–12 tokens de búsqueda"
            } else {
                "Costo Tavily ${detectedMode.command}: ${detectedMode.baseCostTokens} token(s) de búsqueda"
            }
            Text(
                text = costText,
                style = MaterialTheme.typography.labelSmall,
                color = c.secondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        // Quick command chips + Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("@busca ", "@exhaustivo ", "@investigación ").forEach { cmd ->
                Text(
                    text = cmd.trim(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier
                        .clip(aes.chipShape())
                        .border(1.dp, accent.copy(alpha = 0.45f), aes.chipShape())
                        .clickable {
                            if (!composerText.startsWith("@")) onComposerChange(cmd + composerText)
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        val hasAnyAttachment = uiState.attachedImages.isNotEmpty() || uiState.attachedDocuments.isNotEmpty()
        val canSend = composerText.isNotBlank() || hasAnyAttachment
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onAttachImage,
                enabled = uiState.selectedModel.supportsVision,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("intelligence_attach_image_button")
            ) {
                Icon(
                    Icons.Default.Image,
                    contentDescription = "Adjuntar imagen",
                    tint = if (uiState.selectedModel.supportsVision) accent else c.textSecondary.copy(alpha = 0.4f)
                )
            }
            IconButton(
                onClick = onAttachDocument,
                enabled = !uiState.isGenerating,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("intelligence_attach_document_button")
            ) {
                Icon(
                    Icons.Default.AttachFile,
                    contentDescription = "Adjuntar documento",
                    tint = if (!uiState.isGenerating) accent else c.textSecondary.copy(alpha = 0.4f)
                )
            }
            OrbitAdaptiveTextField(
                value = composerText,
                onValueChange = onComposerChange,
                placeholder = "Pregunta o usa @busca, @exhaustivo, @investigación",
                modifier = Modifier.weight(1f).testTag("intelligence_prompt_input"),
                maxLines = 4
            )
            IconButton(
                onClick = if (uiState.isGenerating) onStopGeneration else onSend,
                enabled = uiState.isGenerating || canSend,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("intelligence_send_button")
            ) {
                if (uiState.isGenerating) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Detener generación",
                        tint = MaterialTheme.colorScheme.error
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar mensaje",
                        tint = if (canSend) accent else c.textSecondary
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ModelFinderTab(
    uiState: IntelligenceUiState,
    models: List<com.example.core.network.AiModelDescriptor>,
    onFind: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var goalText by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Describe qué quieres lograr", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "No necesitas saber nombres técnicos. ORBIT evalúa capacidades, costo y multimodalidad para recomendarte el modelo ideal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                OrbitAdaptiveTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    placeholder = "Ej: Quiero un modelo que analice diseños de interfaces y escriba poesía",
                    modifier = Modifier.fillMaxWidth().testTag("model_finder_input"),
                    maxLines = 3
                )
                Spacer(Modifier.height(10.dp))
                OrbitActionButton(
                    text = if (uiState.finderLoading) "Evaluando catálogo..." else "Encontrar modelos",
                    icon = Icons.Default.AutoAwesome,
                    enabled = goalText.isNotBlank() && !uiState.finderLoading,
                    onClick = { onFind(goalText) },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth().testTag("model_finder_submit")
                )
            }
        }

        uiState.finderError?.let { err ->
            item {
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }

        items(uiState.finderResults) { rec ->
            OrbitPanel(
                accentColor = accent,
                onClick = { onSelectModel(rec.modelId) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(rec.modelName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                    Text(rec.strengthTag.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent)
                }
                Spacer(Modifier.height(4.dp))
                Text(rec.reason, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Spacer(Modifier.height(6.dp))
                val existsInCatalog = models.any { it.id == rec.modelId }
                Text(
                    text = if (existsInCatalog) "Toca para activar en Conversación →" else "ID: ${rec.modelId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun ModelComparisonTab(
    uiState: IntelligenceUiState,
    models: List<com.example.core.network.AiModelDescriptor>,
    onPickCompareModel: (com.example.core.network.AiModelDescriptor) -> Unit,
    onCompare: (String) -> Unit,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var prompt by rememberSaveable { mutableStateOf("") }
    var showRightPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Comparación lado a lado", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("MODELO A", style = MaterialTheme.typography.labelSmall, color = accent)
                        Text(uiState.selectedModel.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(modifier = Modifier.weight(1f).clickable { showRightPicker = true }) {
                        Text("MODELO B (TOCA)", style = MaterialTheme.typography.labelSmall, color = c.secondary)
                        Text(uiState.compareModel.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OrbitAdaptiveTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = "Prompt para evaluar ambos modelos...",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OrbitActionButton(
                    text = if (uiState.comparisonLoading) "Comparando..." else "Ejecutar comparación",
                    icon = Icons.Default.CompareArrows,
                    enabled = prompt.isNotBlank() && !uiState.comparisonLoading,
                    onClick = { onCompare(prompt) },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        uiState.comparisonResult?.let { res ->
            item {
                OrbitPanel(accentColor = accent) {
                    Text(res.leftModelName, style = MaterialTheme.typography.titleMedium, color = accent)
                    Text(res.leftMeta, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text(res.leftResponse, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                }
            }
            item {
                OrbitPanel(accentColor = c.secondary) {
                    Text(res.rightModelName, style = MaterialTheme.typography.titleMedium, color = c.secondary)
                    Text(res.rightMeta, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text(res.rightResponse, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                }
            }
        }
    }

    if (showRightPicker) {
        ModelCatalogDialog(
            models = models,
            selectedModel = uiState.compareModel,
            isRefreshing = false,
            statusMessage = null,
            onRefresh = {},
            onSelect = {
                onPickCompareModel(it)
                showRightPicker = false
            },
            onDismiss = { showRightPicker = false }
        )
    }
}

@Composable
private fun HistoryAndTokensTab(
    conversations: List<com.example.core.firebase.IntelligenceConversation>,
    searchLogs: List<SearchTokenLog>,
    remainingTokens: Long,
    showCostMetrics: Boolean,
    onSelectConversation: (com.example.core.firebase.IntelligenceConversation) -> Unit,
    onBookmarkConversation: (com.example.core.firebase.IntelligenceConversation) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onTogglePinConversation: (com.example.core.firebase.IntelligenceConversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    pendingDeletionIds: Set<String> = emptySet(),
    onUndoDeletion: (String) -> Unit = {},
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<com.example.core.firebase.IntelligenceConversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deletingConv by remember { mutableStateOf<com.example.core.firebase.IntelligenceConversation?>(null) }

    val filteredConversations = remember(conversations, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) conversations
        else conversations.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.lastMessagePreview.contains(q, ignoreCase = true) ||
                it.modelName.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (pendingDeletionIds.isNotEmpty()) item { ConversationUndoBanner(pendingDeletionIds, onUndoDeletion) }
        item {
            OrbitPanel(accentColor = accent) {
                Text("Saldo de tokens de búsqueda Tavily", style = MaterialTheme.typography.labelSmall, color = accent)
                Spacer(Modifier.height(4.dp))
                Text("$remainingTokens tokens disponibles", style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                Text(
                    "@busca = 1 · @exhaustivo = 3 · @investigación = hasta 12 (protegido en servidor)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("CONVERSACIONES GUARDADAS (${conversations.size})", style = MaterialTheme.typography.labelMedium, color = accent)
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
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Buscar conversación por título o texto...",
                        modifier = Modifier.weight(1f)
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda", tint = c.textSecondary)
                        }
                    }
                }
            }
        }

        if (filteredConversations.isEmpty()) {
            item {
                Text(
                    text = if (conversations.isEmpty()) {
                        "Aún no tienes conversaciones guardadas."
                    } else {
                        "Ninguna conversación coincide con \"$searchQuery\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            }
        }

        items(filteredConversations, key = { it.id }) { conv ->
            OrbitPanel(
                accentColor = if (conv.pinned) accent else null,
                onClick = { onSelectConversation(conv) }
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
                                Icon(Icons.Default.PushPin, contentDescription = "Fijada", tint = accent, modifier = Modifier.size(14.dp))
                            }
                            Text(conv.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            if (showCostMetrics) {
                                "${conv.modelName} · ${conv.messageCount} msgs · ${conv.totalTokensUsed} tok · $${"%.4f".format(conv.estimatedCostUsd)}"
                            } else {
                                "${conv.modelName} · ${conv.messageCount} mensajes"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        if (conv.lastMessagePreview.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(conv.lastMessagePreview, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { onTogglePinConversation(conv) }, modifier = Modifier.minimumInteractiveComponentSize()) {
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
                        Icon(Icons.Default.Edit, contentDescription = "Renombrar conversación", tint = c.textSecondary)
                    }
                    IconButton(onClick = { onBookmarkConversation(conv) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Guardar en Colecciones", tint = c.secondary)
                    }
                    IconButton(onClick = { deletingConv = conv }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar conversación", tint = c.textSecondary)
                    }
                }
            }
        }

        if (searchLogs.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("REGISTRO DE BÚSQUEDAS TAVILY", style = MaterialTheme.typography.labelMedium, color = c.secondary)
            }
            items(searchLogs.take(15), key = { it.id.ifBlank { it.query + it.tokensCharged } }) { log ->
                OrbitPanel(contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.query, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            text = if (log.status == "completed") "-${log.tokensCharged} tok" else "0 tok (fallo)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (log.status == "completed") c.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                    Text("${log.mode.uppercase()} · ${log.resultCount} fuentes", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                }
            }
        }
    }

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
                            onRenameConversation(conv.id, renameDraft)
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
                    "Se eliminará \"${conv.title}\" y todos sus mensajes guardados.",
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(conv.id)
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

