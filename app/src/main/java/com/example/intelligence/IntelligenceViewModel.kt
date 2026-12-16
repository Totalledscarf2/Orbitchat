package com.example.intelligence

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.ai.OrbitDocumentAttachment
import com.example.core.ai.SmartMemoryEngine
import com.example.core.ai.SmartMemoryUpdateEvent
import com.example.core.firebase.IntelligenceConversation
import com.example.core.firebase.IntelligenceMessage
import com.example.core.firebase.OrbitUserProfile
import com.example.core.firebase.SearchTokenLog
import com.example.core.local.CachedAiModelEntity
import com.example.core.local.MemoryCategory
import com.example.core.local.SmartMemoryConfig
import com.example.core.local.SmartMemoryEntry
import com.example.core.network.AiModelDescriptor
import com.example.core.network.SecretsConfig
import com.example.core.network.TavilyExecutionResult
import com.example.core.network.TavilySearchMode
import com.example.core.network.TavilySource
import com.google.firebase.ai.type.Schema
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class ModelFinderRecommendation(
    val modelId: String,
    val modelName: String,
    val reason: String,
    val strengthTag: String
)

data class ModelComparisonResult(
    val prompt: String,
    val leftModelName: String,
    val leftResponse: String,
    val leftMeta: String,
    val rightModelName: String,
    val rightResponse: String,
    val rightMeta: String
)

data class IntelligenceUiState(
    val activeConversationId: String? = null,
    val selectedModel: AiModelDescriptor = builtInGeminiModels.first(),
    val compareModel: AiModelDescriptor = builtInGeminiModels[1],
    val temperature: Double = 0.7,
    val maxTokens: Int = 2048,
    val autonomousSearchEnabled: Boolean = true,
    val isRefreshingCatalog: Boolean = false,
    val catalogMessage: String? = null,
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val pipelineStatus: String? = null,
    val errorMessage: String? = null,
    val attachedImages: List<Bitmap> = emptyList(),
    val attachedDocuments: List<OrbitDocumentAttachment> = emptyList(),
    val finderLoading: Boolean = false,
    val finderResults: List<ModelFinderRecommendation> = emptyList(),
    val finderError: String? = null,
    val comparisonLoading: Boolean = false,
    val comparisonResult: ModelComparisonResult? = null,
    val lastMemoryEvent: SmartMemoryUpdateEvent? = null,
    val failedPartial: String = "",
    val lastFailedPrompt: String? = null
)

val builtInGeminiModels = listOf(
    AiModelDescriptor(
        id = "gemini-4-hydrogen",
        name = "Gemini 4 Hydrogen",
        provider = "firebase_ai",
        description = "Modelo insignia equilibrado de alta inteligencia, razonamiento rápido y visión multimodal nativa sin clave externa.",
        contextLength = 1_000_000,
        promptPricePerMillion = 0.0,
        completionPricePerMillion = 0.0,
        supportsVision = true,
        supportsFiles = true,
        supportsTools = true,
        modalityLabel = "text+image->text"
    ),
    AiModelDescriptor(
        id = "gemini-3.5-flash-lite",
        name = "Gemini 3.5 Flash-Lite",
        provider = "firebase_ai",
        description = "Modelo ultrarrápido de baja latencia ideal para respuestas inmediatas y resúmenes.",
        contextLength = 1_000_000,
        promptPricePerMillion = 0.0,
        completionPricePerMillion = 0.0,
        supportsVision = true,
        supportsFiles = true,
        supportsTools = false,
        modalityLabel = "text+image->text"
    ),
    AiModelDescriptor(
        id = "gemini-3.8-flash",
        name = "Gemini 3.8 Flash",
        provider = "firebase_ai",
        description = "Modelo multimodal versátil de alto rendimiento para síntesis analítica.",
        contextLength = 1_000_000,
        promptPricePerMillion = 0.0,
        completionPricePerMillion = 0.0,
        supportsVision = true,
        supportsFiles = true,
        supportsTools = true,
        modalityLabel = "text+image->text"
    )
)

class IntelligenceViewModel(
    private val container: OrbitContainer,
    private val currentUserId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(IntelligenceUiState())
    val uiState: StateFlow<IntelligenceUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var replacingAssistant = false
    private var assistantCommitStarted = false
    private var generationModel: AiModelDescriptor? = null
    private var recentTurn: RecentTurn? = null

    private data class RecentTurn(
        val conversationId: String,
        val displayText: String,
        val prompt: String,
        val images: List<Bitmap>,
        val documents: List<OrbitDocumentAttachment>
    )

    val isSignedIn: Boolean get() = !currentUserId.isNullOrBlank()

    val profileState: StateFlow<OrbitUserProfile?> = (
        if (currentUserId.isNullOrBlank()) flowOf(null)
        else container.firestoreRepo.observeUserProfile(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(null)
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val conversations: StateFlow<List<IntelligenceConversation>> = (
        if (currentUserId.isNullOrBlank()) container.intelligenceStore.conversationsFlow
            .catch { emit(emptyList()) }
        else container.firestoreRepo.observeConversations(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val searchLogs: StateFlow<List<SearchTokenLog>> = (
        if (currentUserId.isNullOrBlank()) flowOf(emptyList())
        else container.firestoreRepo.observeSearchLogs(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val catalogModels: StateFlow<List<AiModelDescriptor>> =
        container.localDb.aiModelDao().observeAll()
            .map { cached ->
                val openRouterList = cached.map {
                    AiModelDescriptor(
                        id = it.id,
                        name = it.name,
                        provider = it.provider,
                        description = it.description,
                        contextLength = it.contextLength,
                        promptPricePerMillion = it.promptPricePerMillion,
                        completionPricePerMillion = it.completionPricePerMillion,
                        supportsVision = it.supportsVision,
                        supportsFiles = it.supportsFiles,
                        supportsTools = it.supportsTools,
                        modalityLabel = it.modalityLabel
                    )
                }
                builtInGeminiModels + openRouterList
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), builtInGeminiModels)

    val smartMemories: StateFlow<List<SmartMemoryEntry>> =
        container.memoryStore.memoriesFlow
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val smartMemoryConfig: StateFlow<SmartMemoryConfig> =
        container.memoryStore.configFlow
            .catch { emit(SmartMemoryConfig()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SmartMemoryConfig())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<IntelligenceMessage>> = _uiState
        .map { it.activeConversationId }
        .distinctUntilChanged()
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(emptyList())
            } else if (currentUserId.isNullOrBlank()) {
                container.intelligenceStore.allMessagesFlow
                    .map { pairs -> pairs.filter { it.first == convId }.map { it.second } }
                    .catch { emit(emptyList()) }
            } else {
                container.firestoreRepo.observeMessages(currentUserId, convId)
                    .catch { err ->
                        if (err is CancellationException && extractFirestore(err) == null) throw err
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        refreshOpenRouterCatalog(silent = true)
    }

    private fun extractFirestore(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()

    fun refreshOpenRouterCatalog(silent: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingCatalog = true, catalogMessage = null) }
            try {
                val models = container.openRouterClient.fetchLiveModels()
                val now = System.currentTimeMillis()
                val entities = models.map { m ->
                    CachedAiModelEntity(
                        id = m.id,
                        name = m.name,
                        provider = m.provider,
                        description = m.description,
                        contextLength = m.contextLength,
                        promptPricePerMillion = m.promptPricePerMillion,
                        completionPricePerMillion = m.completionPricePerMillion,
                        supportsVision = m.supportsVision,
                        supportsFiles = m.supportsFiles,
                        supportsTools = m.supportsTools,
                        modalityLabel = m.modalityLabel,
                        updatedAtMs = now
                    )
                }
                if (entities.isEmpty()) throw IllegalStateException("OpenRouter devolvió un catálogo vacío; se conservó la lista anterior.")
                container.localDb.aiModelDao().replaceProvider("openrouter", entities)
                _uiState.update {
                    it.copy(
                        isRefreshingCatalog = false,
                        catalogMessage = if (silent) null else "Catálogo actualizado: ${entities.size} modelos de OpenRouter."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("IntelligenceVM", "Failed to fetch OpenRouter catalog", e)
                _uiState.update {
                    it.copy(
                        isRefreshingCatalog = false,
                        catalogMessage = if (silent) null else "OpenRouter catálogo: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun selectModel(model: AiModelDescriptor) {
        _uiState.update { it.copy(selectedModel = model, errorMessage = null) }
        val convId = _uiState.value.activeConversationId
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                if (!convId.isNullOrBlank()) {
                    container.intelligenceStore.updateConversationParams(
                        conversationId = convId,
                        modelId = model.id,
                        modelName = model.name,
                        provider = model.provider,
                        temperature = _uiState.value.temperature,
                        maxTokens = _uiState.value.maxTokens.toLong()
                    )
                }
            } else {
                container.firestoreRepo.updatePreferredModel(model.id)
                if (!convId.isNullOrBlank()) {
                    container.firestoreRepo.updateConversationParams(
                        conversationId = convId,
                        modelId = model.id,
                        modelName = model.name,
                        provider = model.provider,
                        temperature = _uiState.value.temperature,
                        maxTokens = _uiState.value.maxTokens.toLong()
                    )
                }
            }
        }
    }

    fun selectCompareModel(model: AiModelDescriptor) {
        _uiState.update { it.copy(compareModel = model) }
    }

    fun updateGenerationParams(temperature: Double, maxTokens: Int, autonomousSearch: Boolean) {
        _uiState.update {
            it.copy(
                temperature = temperature.coerceIn(0.0, 2.0),
                maxTokens = maxTokens.coerceIn(256, 16384),
                autonomousSearchEnabled = autonomousSearch
            )
        }
    }

    fun addImageAttachment(bitmap: Bitmap) {
        _uiState.update { state ->
            state.copy(attachedImages = (state.attachedImages + bitmap).take(3), errorMessage = null)
        }
    }

    fun removeImageAttachment(index: Int) {
        _uiState.update { state ->
            state.copy(attachedImages = state.attachedImages.filterIndexed { i, _ -> i != index })
        }
    }

    fun addDocumentAttachment(doc: OrbitDocumentAttachment) {
        _uiState.update { state ->
            val deduped = state.attachedDocuments.filterNot {
                it.fileName == doc.fileName && it.sizeBytes == doc.sizeBytes
            }
            if (deduped.size >= 3) {
                state.copy(errorMessage = "Puedes adjuntar máximo 3 documentos por mensaje.")
            } else {
                state.copy(attachedDocuments = deduped + doc, errorMessage = null)
            }
        }
    }

    fun removeDocumentAttachment(index: Int) {
        _uiState.update { state ->
            state.copy(attachedDocuments = state.attachedDocuments.filterIndexed { i, _ -> i != index })
        }
    }

    fun showAttachmentError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun selectConversation(conversation: IntelligenceConversation) {
        if (_uiState.value.activeConversationId != conversation.id) stopGeneration()
        val matchedModel = catalogModels.value.firstOrNull { it.id == conversation.modelId }
            ?: _uiState.value.selectedModel
        _uiState.update {
            it.copy(
                activeConversationId = conversation.id,
                lastFailedPrompt = null, failedPartial = "",
                selectedModel = matchedModel,
                temperature = conversation.temperature,
                maxTokens = conversation.maxTokens.toInt(),
                errorMessage = null
            )
        }
    }

    fun startNewConversation() {
        stopGeneration()
        _uiState.update {
            it.copy(
                activeConversationId = null,
                lastFailedPrompt = null, failedPartial = "",
                streamingText = "",
                pipelineStatus = null,
                errorMessage = null
            )
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.intelligenceStore.deleteConversation(conversationId)
            } else {
                container.firestoreRepo.deleteConversation(conversationId)
            }
            if (_uiState.value.activeConversationId == conversationId) {
                _uiState.update { it.copy(activeConversationId = null) }
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val clean = newTitle.trim().take(120)
        if (clean.isBlank()) return
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.intelligenceStore.renameConversation(conversationId, clean)
            } else {
                container.firestoreRepo.renameConversation(conversationId, clean)
            }
        }
    }

    fun togglePinConversation(conversation: IntelligenceConversation) {
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                container.intelligenceStore.togglePinConversation(conversation.id)
            } else {
                container.firestoreRepo.togglePinConversation(conversation.id, conversation.pinned)
            }
        }
    }

    fun stopGeneration() {
        val state = _uiState.value
        val partial = state.streamingText.trim()
        val convId = state.activeConversationId
        if (!state.isGenerating) return
        val model = generationModel ?: state.selectedModel
        val wasReplacing = replacingAssistant
        val wasSaving = assistantCommitStarted
        generationJob?.cancel()
        generationJob = null
        generationModel = null
        replacingAssistant = false
        assistantCommitStarted = false
        _uiState.update {
            it.copy(
                isGenerating = false,
                streamingText = "",
                pipelineStatus = null
            )
        }
        if (!wasReplacing && !wasSaving && partial.isNotBlank() && !convId.isNullOrBlank()) {
            val stoppedContent = "$partial\n\n_(Generación detenida)_"
            viewModelScope.launch {
                if (currentUserId.isNullOrBlank()) {
                    container.intelligenceStore.appendMessage(
                        conversationId = convId,
                        role = "assistant",
                        content = stoppedContent,
                        modelId = model.id,
                        modelName = model.name,
                        provider = model.provider,
                        searchMode = "none",
                        searchTokensSpent = 0L,
                        sourcesJson = "[]",
                        hasAttachment = false,
                        tokensDelta = (partial.length / 4).toLong().coerceAtLeast(1L),
                        costDeltaUsd = 0.0
                    )
                } else {
                    container.firestoreRepo.appendMessageAndUpdateConversation(
                        conversationId = convId,
                        role = "assistant",
                        content = stoppedContent,
                        modelId = model.id,
                        modelName = model.name,
                        provider = model.provider,
                        searchMode = "none",
                        searchTokensSpent = 0L,
                        sourcesJson = "[]",
                        hasAttachment = false,
                        tokensDelta = (partial.length / 4).toLong().coerceAtLeast(1L),
                        costDeltaUsd = 0.0
                    )
                }
            }
        }
    }

    fun retryLastFailedMessage() {
        val state = _uiState.value
        val failed = state.lastFailedPrompt ?: return
        if (state.isGenerating) return
        val cached = recentTurn?.takeIf { it.conversationId == state.activeConversationId && it.prompt == failed }
        val lastUser = activeMessages.value.lastOrNull { it.role == "user" }
        if (cached != null && lastUser?.content != cached.displayText) {
            _uiState.update { it.copy(errorMessage = "Espera a que se sincronice el mensaje antes de reintentar.") }
            return
        }
        _uiState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
        if (cached != null || lastUser?.content?.trim() == failed.trim()) {
            regenerateLastResponse()
        } else {
            sendMessage(failed)
        }
    }

    fun resumeResponse() {
        val state = _uiState.value
        val cached = recentTurn ?: return
        if (state.failedPartial.isBlank() || cached.conversationId != state.activeConversationId ||
            state.lastFailedPrompt != cached.prompt) return
        if (activeMessages.value.lastOrNull { it.role == "user" }?.content != cached.displayText) {
            _uiState.update { it.copy(errorMessage = "Espera a que se sincronice el mensaje para continuar.") }
            return
        }
        regenerateLastResponse(state.failedPartial)
    }

    fun regenerateLastResponse(prefix: String = "") {
        val state = _uiState.value
        if (state.isGenerating) return
        val convId = state.activeConversationId ?: return
        val messages = activeMessages.value
        val lastUserIndex = messages.indexOfLast { it.role == "user" }
        if (lastUserIndex < 0) return
        val lastUserMsg = messages[lastUserIndex]
        val lastAssistantToReplace = messages.lastOrNull()?.takeIf { it.role == "assistant" && it.id.isNotBlank() }
        val cached = recentTurn?.takeIf { it.conversationId == convId && it.displayText == lastUserMsg.content }
        val hasNewAttachments = state.attachedImages.isNotEmpty() || state.attachedDocuments.isNotEmpty()
        val images = if (hasNewAttachments) state.attachedImages else cached?.images.orEmpty()
        val documents = if (hasNewAttachments) state.attachedDocuments else cached?.documents.orEmpty()
        val originalPrompt = cached?.prompt ?: lastUserMsg.content
        if (lastUserMsg.hasAttachment && images.isEmpty() && documents.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Vuelve a adjuntar los archivos originales antes de regenerar. La respuesta anterior sigue guardada.") }
            return
        }

        val model = state.selectedModel
        val validation = when {
            model.provider == "openrouter" && !SecretsConfig.isOpenRouterConfigured ->
                "OpenRouter API Key no configurada. Agrégala en Llaves o cambia a Gemini integrado."
            images.isNotEmpty() && !model.supportsVision -> "${model.name} no admite adjuntos visuales."
            documents.any { it.isPdf } && !model.supportsFiles -> "${model.name} no admite archivos PDF nativos."
            documents.count { it.isPdf } > 2 && model.provider == "openrouter" ->
                "OpenRouter admite hasta dos PDF por mensaje en Orbitchat."
            else -> null
        }
        if (validation != null) {
            _uiState.update { it.copy(errorMessage = validation) }
            return
        }

        if (hasNewAttachments) {
            recentTurn = RecentTurn(convId, lastUserMsg.content, originalPrompt, images, documents)
        }

        val (explicitMode, cleanQuery) = detectCommandPreview(originalPrompt)
        val historyWithoutTail = messages.take(lastUserIndex).map { it.role to it.content }

        generationJob?.cancel()
        generationModel = model
        replacingAssistant = lastAssistantToReplace != null
        assistantCommitStarted = false
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = prefix,
                    errorMessage = null,
                    lastFailedPrompt = null,
                    pipelineStatus = "Regenerando respuesta con ${model.name}..."
                )
            }
            executeAssistantTurn(
                convId = convId,
                trimmedUserPrompt = originalPrompt,
                cleanQuery = cleanQuery,
                explicitMode = explicitMode,
                model = model,
                bitmaps = images,
                documents = documents,
                historyPairs = historyWithoutTail,
                temperature = state.temperature,
                maxTokens = state.maxTokens,
                autonomousSearchEnabled = state.autonomousSearchEnabled,
                prefix = prefix,
                replaceAssistantId = lastAssistantToReplace?.id
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, finderError = null, lastFailedPrompt = null) }
    }

    fun dismissMemoryEvent() {
        _uiState.update { it.copy(lastMemoryEvent = null) }
    }

    fun addManualMemory(content: String, category: MemoryCategory) {
        viewModelScope.launch {
            val added = container.memoryStore.addManualMemory(content = content, category = category)
            if (added != null) {
                if (!currentUserId.isNullOrBlank()) {
                    container.firestoreRepo.saveSmartMemory(added)
                }
                _uiState.update {
                    it.copy(lastMemoryEvent = SmartMemoryUpdateEvent(addedContents = listOf(added.content)))
                }
            }
        }
    }

    fun updateSmartMemory(id: String, content: String, category: MemoryCategory) {
        viewModelScope.launch {
            val updated = container.memoryStore.updateMemoryContent(id, content, category)
            if (updated != null && !currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemory(updated)
            }
        }
    }

    fun toggleMemoryPin(id: String) {
        viewModelScope.launch {
            val toggled = container.memoryStore.togglePin(id)
            if (toggled != null && !currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemory(toggled)
            }
        }
    }

    fun deleteSmartMemory(id: String) {
        viewModelScope.launch {
            container.memoryStore.deleteMemory(id)
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.deleteSmartMemory(id)
            }
        }
    }

    fun clearAllSmartMemories() {
        viewModelScope.launch {
            container.memoryStore.clearAllMemories()
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.clearAllSmartMemories()
            }
            _uiState.update { it.copy(lastMemoryEvent = null) }
        }
    }

    fun setAutoMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = container.memoryStore.updateConfig { it.copy(autoMemoryEnabled = enabled) }
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemoryConfig(updated)
            }
        }
    }

    fun setUseMemoryInConversations(enabled: Boolean) {
        viewModelScope.launch {
            val updated = container.memoryStore.updateConfig { it.copy(useMemoryInConversations = enabled) }
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemoryConfig(updated)
            }
        }
    }

    fun saveGlobalPromptConfig(prompt: String, enabled: Boolean, applyToSingulus: Boolean) {
        viewModelScope.launch {
            val updated = container.memoryStore.updateConfig {
                it.copy(
                    globalPrompt = prompt.trim(),
                    globalPromptEnabled = enabled,
                    applyGlobalPromptToSingulus = applyToSingulus
                )
            }
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemoryConfig(updated)
            }
        }
    }

    fun setApplyGlobalPromptToSingulus(apply: Boolean) {
        viewModelScope.launch {
            val updated = container.memoryStore.updateConfig { it.copy(applyGlobalPromptToSingulus = apply) }
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.saveSmartMemoryConfig(updated)
            }
        }
    }

    fun detectCommandPreview(input: String): Pair<TavilySearchMode?, String> {
        val trimmed = input.trim()
        return when {
            trimmed.startsWith("@investigación", ignoreCase = true) ->
                TavilySearchMode.INVESTIGACION to trimmed.drop("@investigación".length).trim()
            trimmed.startsWith("@investigacion", ignoreCase = true) ->
                TavilySearchMode.INVESTIGACION to trimmed.drop("@investigacion".length).trim()
            trimmed.startsWith("@exhaustivo", ignoreCase = true) ->
                TavilySearchMode.EXHAUSTIVO to trimmed.drop("@exhaustivo".length).trim()
            trimmed.startsWith("@busca", ignoreCase = true) ->
                TavilySearchMode.BUSCA to trimmed.drop("@busca".length).trim()
            else -> null to trimmed
        }
    }

    fun branchAt(message: IntelligenceMessage, edit: String?) {
        val state = _uiState.value
        val source = state.activeConversationId ?: return
        val messages = activeMessages.value
        val index = messages.indexOf(message)
        if (state.isGenerating || index < 0 || (edit != null && (message.role != "user" || edit.isBlank()))) return
        if (state.attachedImages.isNotEmpty() || state.attachedDocuments.isNotEmpty()) {
            showAttachmentError("Retira los adjuntos del borrador antes de crear una rama.")
            return
        }
        val seed = messages.take(if (edit == null) index + 1 else index)
        val model = state.selectedModel
        val title = "Rama · " + (edit ?: message.content).trim().take(48)
        _uiState.update { it.copy(isGenerating = true, pipelineStatus = "Creando rama…", errorMessage = null) }
        generationJob = viewModelScope.launch {
            try {
                val id = if (currentUserId.isNullOrBlank()) {
                    container.intelligenceStore.createConversation(title, model.id, model.name, model.provider,
                        state.temperature, state.maxTokens.toLong(), seed)
                } else {
                    container.firestoreRepo.createConversation(title, model.id, model.name, model.provider,
                        state.temperature, state.maxTokens.toLong(), seed).getOrThrow()
                }
                currentCoroutineContext().ensureActive()
                if (_uiState.value.activeConversationId != source) return@launch
                generationJob = null
                _uiState.update { it.copy(activeConversationId = id, isGenerating = false,
                    pipelineStatus = null, lastFailedPrompt = null, failedPartial = "", streamingText = "") }
                if (edit != null) sendMessage(edit, seed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isGenerating = false, pipelineStatus = null,
                    errorMessage = e.localizedMessage ?: "No se pudo crear la rama.") }
            }
        }
    }

    fun sendMessage(rawPrompt: String, seed: List<IntelligenceMessage>? = null) {
        val state = _uiState.value
        val rawTrimmed = rawPrompt.trim()
        val bitmaps = state.attachedImages
        val documents = state.attachedDocuments
        val hasAnyAttachment = bitmaps.isNotEmpty() || documents.isNotEmpty()
        if ((rawTrimmed.isBlank() && !hasAnyAttachment) || state.isGenerating) return

        val effectivePrompt = rawTrimmed.ifBlank {
            when {
                documents.isNotEmpty() && bitmaps.isNotEmpty() -> "Analiza los archivos e imágenes adjuntas."
                documents.isNotEmpty() -> "Analiza los documentos adjuntos."
                else -> "Analiza las imágenes adjuntas."
            }
        }

        val model = state.selectedModel

        if (bitmaps.isNotEmpty() && !model.supportsVision) {
            _uiState.update {
                it.copy(errorMessage = "${model.name} no admite adjuntos visuales. Selecciona un modelo multimodal.")
            }
            return
        }

        if (documents.any { it.isPdf } && !model.supportsFiles) {
            _uiState.update {
                it.copy(
                    errorMessage = "${model.name} no admite archivos PDF nativos. Selecciona Gemini integrado o un modelo compatible con archivos."
                )
            }
            return
        }

        if (model.provider == "openrouter" && !SecretsConfig.isOpenRouterConfigured) {
            _uiState.update {
                it.copy(
                    errorMessage = "OpenRouter API Key no configurada. Agrégala en el apartado Llaves o cambia a un modelo Gemini integrado."
                )
            }
            return
        }

        if (model.provider == "openrouter" && documents.count { it.isPdf } > 2) {
            _uiState.update { it.copy(errorMessage = "OpenRouter admite hasta dos PDF por mensaje en Orbitchat.") }
            return
        }

        val (explicitMode, cleanQuery) = detectCommandPreview(effectivePrompt)
        if (explicitMode != null && cleanQuery.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Escribe una consulta después de ${explicitMode.command}.") }
            return
        }
        if (explicitMode != null) {
            if (currentUserId.isNullOrBlank()) {
                _uiState.update {
                    it.copy(errorMessage = "Los comandos web (${explicitMode.command}) usan tokens de cuenta. Inicia sesión en Cuenta o escribe tu consulta normal sin @ para usar el chat local.")
                }
                return
            }
            if (!SecretsConfig.isTavilyConfigured) {
                _uiState.update {
                    it.copy(errorMessage = "Tavily API Key no configurada en el apartado Llaves para ejecutar ${explicitMode.command}.")
                }
                return
            }
            val remaining = profileState.value?.searchTokensRemaining ?: 0L
            if (remaining < explicitMode.baseCostTokens) {
                _uiState.update {
                    it.copy(errorMessage = "Tokens de búsqueda insuficientes ($remaining restantes; ${explicitMode.command} requiere al menos ${explicitMode.baseCostTokens}).")
                }
                return
            }
        }

        val displayMessage = if (documents.isEmpty()) {
            effectivePrompt
        } else {
            val docLine = "📎 ${documents.joinToString(", ") { it.fileName }}"
            if (rawTrimmed.isBlank()) docLine else "$rawTrimmed\n\n$docLine"
        }

        val historyPairs = if (state.activeConversationId == null) emptyList() else {
            (seed ?: activeMessages.value).map { it.role to it.content }
        }
        generationJob?.cancel()
        generationModel = model
        replacingAssistant = false
        assistantCommitStarted = false
        recentTurn = null
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    errorMessage = null,
                    lastFailedPrompt = null,
                    attachedImages = emptyList(),
                    attachedDocuments = emptyList(),
                    pipelineStatus = if (explicitMode != null) "Preparando ${explicitMode.label} en Tavily..." else "Conectando con ${model.name}..."
                )
            }

            try {
                // Ensure conversation exists (Firestore when signed in, DataStore when guest)
                val defaultTitle = documents.firstOrNull()?.fileName?.take(48) ?: "Sesión ORBIT"
                val convId = state.activeConversationId ?: run {
                    val created = if (currentUserId.isNullOrBlank()) {
                        container.intelligenceStore.createConversation(
                            title = cleanQuery.take(48).ifBlank { defaultTitle },
                            modelId = model.id,
                            modelName = model.name,
                            provider = model.provider,
                            temperature = state.temperature,
                            maxTokens = state.maxTokens.toLong()
                        )
                    } else {
                        container.firestoreRepo.createConversation(
                            title = cleanQuery.take(48).ifBlank { defaultTitle },
                            modelId = model.id,
                            modelName = model.name,
                            provider = model.provider,
                            temperature = state.temperature,
                            maxTokens = state.maxTokens.toLong()
                        ).getOrThrow()
                    }
                    _uiState.update { it.copy(activeConversationId = created) }
                    created
                }

                // Persist user message immediately
                if (currentUserId.isNullOrBlank()) {
                    container.intelligenceStore.appendMessage(
                        conversationId = convId,
                        role = "user",
                        content = displayMessage,
                        modelId = model.id,
                        modelName = model.name,
                        provider = model.provider,
                        searchMode = "none",
                        searchTokensSpent = 0L,
                        sourcesJson = "[]",
                        hasAttachment = hasAnyAttachment,
                        tokensDelta = 0L,
                        costDeltaUsd = 0.0
                    )
                } else {
                    container.firestoreRepo.appendMessageAndUpdateConversation(
                        conversationId = convId,
                        role = "user",
                        content = displayMessage,
                        modelId = model.id,
                        modelName = model.name,
                        provider = model.provider,
                        searchMode = explicitMode?.firestoreMode ?: "none",
                        searchTokensSpent = 0L,
                        sourcesJson = "[]",
                        hasAttachment = hasAnyAttachment,
                        tokensDelta = 0L,
                        costDeltaUsd = 0.0
                    ).getOrThrow()
                }

                recentTurn = RecentTurn(convId, displayMessage, effectivePrompt, bitmaps, documents)
                executeAssistantTurn(
                    convId = convId,
                    trimmedUserPrompt = effectivePrompt,
                    cleanQuery = cleanQuery,
                    explicitMode = explicitMode,
                    model = model,
                    bitmaps = bitmaps,
                    documents = documents,
                    historyPairs = historyPairs,
                    temperature = state.temperature,
                    maxTokens = state.maxTokens,
                    autonomousSearchEnabled = state.autonomousSearchEnabled
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("IntelligenceVM", "Generation setup failed", e)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        pipelineStatus = null,
                        failedPartial = "",
                    lastFailedPrompt = effectivePrompt,
                        attachedImages = bitmaps,
                        attachedDocuments = documents,
                        errorMessage = e.localizedMessage ?: "Error al procesar la solicitud."
                    )
                }
            }
        }
    }

    private suspend fun executeAssistantTurn(
        convId: String,
        trimmedUserPrompt: String,
        cleanQuery: String,
        explicitMode: TavilySearchMode?,
        model: AiModelDescriptor,
        bitmaps: List<Bitmap>,
        documents: List<OrbitDocumentAttachment>,
        historyPairs: List<Pair<String, String>>,
        temperature: Double,
        maxTokens: Int,
        autonomousSearchEnabled: Boolean,
        prefix: String = "",
        replaceAssistantId: String? = null
    ) {
        val turnJob = currentCoroutineContext()[Job]
        val publishPartial: (String) -> Unit = { partial ->
            _uiState.update { state ->
                if (turnJob?.isActive == true && state.isGenerating && state.activeConversationId == convId) {
                    state.copy(streamingText = prefix + partial)
                } else state
            }
        }
        try {
            // Execute explicit Tavily search if requested
            var tavilyExec: TavilyExecutionResult? = null
            var searchTokensSpent = 0L
            if (prefix.isEmpty() && explicitMode != null && !currentUserId.isNullOrBlank()) {
                _uiState.update {
                    it.copy(pipelineStatus = "Tavily (${explicitMode.command}): recuperando fuentes web...")
                }
                try {
                    tavilyExec = container.tavilyClient.search(cleanQuery, explicitMode)
                    searchTokensSpent = tavilyExec.actualTokensConsumed.toLong()
                    container.firestoreRepo.recordTavilySearchCharge(
                        query = cleanQuery,
                        mode = explicitMode.firestoreMode,
                        tokensToDeduct = searchTokensSpent,
                        resultCount = tavilyExec.sources.size.toLong(),
                        succeeded = true
                    ).getOrThrow()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    container.firestoreRepo.recordTavilySearchCharge(
                        query = cleanQuery,
                        mode = explicitMode.firestoreMode,
                        tokensToDeduct = 0L,
                        resultCount = 0L,
                        succeeded = false
                    )
                    throw e
                }
            }

            val enrichedPrompt = if (prefix.isNotEmpty()) {
                continuationPrompt(trimmedUserPrompt, prefix)
            } else if (tavilyExec != null) {
                buildTavilyGroundedPrompt(cleanQuery, tavilyExec)
            } else {
                trimmedUserPrompt
            }

            _uiState.update {
                it.copy(
                    pipelineStatus = if (tavilyExec != null) {
                        "Analizando ${tavilyExec.sources.size} fuentes (${tavilyExec.actualTokensConsumed} tokens) y sintetizando respuesta..."
                    } else {
                        "${model.name} generando respuesta..."
                    }
                )
            }

            var finalReply = ""
            var tokensDelta = 0L
            var costDelta = 0.0

            val memConfig = container.memoryStore.getCurrentConfig()
            val storedMemories = container.memoryStore.getCurrentMemories()
            val baseSystemPrompt = "Eres ORBIT Intelligence. Responde en el idioma del usuario con precisión editorial y técnica. " +
                "Si recibes fuentes de Tavily, cítalas con [1], [2], etc. Nunca inventes fuentes."
            val composedSystemPrompt = SmartMemoryEngine.composeSystemPrompt(
                basePrompt = baseSystemPrompt,
                config = memConfig,
                memories = storedMemories,
                isSingulus = false
            )

            val bounded = budgetHistory(
                historyPairs, model.contextLength, maxTokens,
                enrichedPrompt.length + composedSystemPrompt.orEmpty().length +
                    com.example.core.ai.DocumentAttachmentHelper.buildTextDocumentsPromptBlock(documents).length,
                bitmaps.size + documents.count { it.isPdf }
            )
            if (model.provider == "firebase_ai") {
                container.geminiAi.streamChat(
                    modelId = model.id,
                    systemPrompt = composedSystemPrompt,
                    history = bounded,
                    userMessage = enrichedPrompt,
                    attachedBitmaps = bitmaps,
                    attachedDocuments = documents,
                    temperature = temperature.toFloat(),
                    maxTokens = maxTokens
                ).collect { partial ->
                    finalReply = partial
                    publishPartial(partial)
                }
                tokensDelta = ((trimmedUserPrompt.length + finalReply.length) / 4).toLong().coerceAtLeast(1L)
            } else {
                val remaining = profileState.value?.searchTokensRemaining ?: 0L
                val result = container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                    model = model,
                    history = bounded,
                    userPrompt = enrichedPrompt,
                    attachedBitmaps = bitmaps,
                    attachedDocuments = documents,
                    temperature = temperature,
                    maxTokens = maxTokens,
                    allowAutonomousTavilyTool = explicitMode == null && autonomousSearchEnabled,
                    canAffordSearchTokens = { needed -> remaining >= needed },
                    onToolStatus = { status ->
                        if (turnJob?.isActive == true) _uiState.update { state ->
                            if (state.isGenerating && state.activeConversationId == convId) state.copy(pipelineStatus = status) else state
                        }
                    },
                    systemPrompt = composedSystemPrompt,
                    onPartialText = publishPartial
                )
                finalReply = result.content
                tokensDelta = result.totalTokens.toLong()
                costDelta = result.estimatedCostUsd

                val autoToolSearch = result.toolSearchExecuted
                if (autoToolSearch != null) {
                    tavilyExec = autoToolSearch
                    searchTokensSpent = autoToolSearch.actualTokensConsumed.toLong()
                    container.firestoreRepo.recordTavilySearchCharge(
                        query = autoToolSearch.query,
                        mode = TavilySearchMode.AUTO.firestoreMode,
                        tokensToDeduct = searchTokensSpent,
                        resultCount = autoToolSearch.sources.size.toLong(),
                        succeeded = true
                    )
                }
            }

            currentCoroutineContext().ensureActive()
            if (finalReply.isBlank()) throw IllegalStateException("El modelo no devolvió texto. Puedes reintentar.")
            finalReply = prefix + finalReply
            val sourcesJson = encodeSourcesJson(tavilyExec?.sources.orEmpty())
            val finalMode = tavilyExec?.mode?.firestoreMode ?: "none"
            assistantCommitStarted = true
            _uiState.update { it.copy(pipelineStatus = "Guardando respuesta…") }

            if (currentUserId.isNullOrBlank()) {
                container.intelligenceStore.appendMessage(
                    conversationId = convId,
                    role = "assistant",
                    content = finalReply,
                    modelId = model.id,
                    modelName = model.name,
                    provider = model.provider,
                    searchMode = finalMode,
                    searchTokensSpent = searchTokensSpent,
                    sourcesJson = sourcesJson,
                    hasAttachment = false,
                    tokensDelta = tokensDelta,
                    costDeltaUsd = costDelta,
                    replaceAssistantId = replaceAssistantId
                )
            } else {
                container.firestoreRepo.appendMessageAndUpdateConversation(
                    conversationId = convId,
                    role = "assistant",
                    content = finalReply,
                    modelId = model.id,
                    modelName = model.name,
                    provider = model.provider,
                    searchMode = finalMode,
                    searchTokensSpent = searchTokensSpent,
                    sourcesJson = sourcesJson,
                    hasAttachment = false,
                    tokensDelta = tokensDelta,
                    costDeltaUsd = costDelta,
                    replaceAssistantId = replaceAssistantId
                ).getOrThrow()
            }

            _uiState.update {
                it.copy(
                    isGenerating = false,
                    streamingText = "",
                    pipelineStatus = null,
                    lastFailedPrompt = null
                )
            }

            if (explicitMode == null) {
                viewModelScope.launch {
                    val event = SmartMemoryEngine.analyzeAndPersistTurn(
                        geminiAi = container.geminiAi,
                        memoryStore = container.memoryStore,
                        userMessage = cleanQuery,
                        assistantReply = finalReply,
                        sourceLabel = "Auto · Chat",
                        firestoreRepo = container.firestoreRepo,
                        userId = currentUserId
                    )
                    if (event != null) {
                        _uiState.update { it.copy(lastMemoryEvent = event) }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("IntelligenceVM", "Generation failed", e)
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    streamingText = "",
                    pipelineStatus = null,
                    failedPartial = it.streamingText.ifBlank { prefix },
                    lastFailedPrompt = trimmedUserPrompt,
                    errorMessage = e.localizedMessage ?: "Error al procesar la solicitud."
                )
            }
        }
    }

    fun runModelFinder(goalDescription: String) {
        val goal = goalDescription.trim()
        if (goal.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(finderLoading = true, finderError = null, finderResults = emptyList()) }
            try {
                val catalogSnapshot = catalogModels.value.take(50).joinToString("\n") { m ->
                    "- id=${m.id} | name=${m.name} | provider=${m.provider} | ctx=${m.contextLength} | vision=${m.supportsVision} | tools=${m.supportsTools} | priceIn=${"%.2f".format(m.promptPricePerMillion)}/1M | desc=${m.description.take(120)}"
                }
                val schema = Schema.obj(
                    properties = mapOf(
                        "recommendations" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "modelId" to Schema.string(),
                                    "modelName" to Schema.string(),
                                    "reason" to Schema.string(),
                                    "strengthTag" to Schema.string()
                                )
                            )
                        )
                    )
                )
                val prompt = """
                    El usuario describe su objetivo en lenguaje natural sin tecnicismos: "$goal"
                    Evalúa el catálogo real disponible en ORBIT y recomienda los 3 mejores modelos (explicando en español claro por qué encajan con su objetivo):
                    $catalogSnapshot
                """.trimIndent()

                val jsonStr = container.geminiAi.generateStructuredJson(prompt, schema)
                val arr = JSONObject(jsonStr).getJSONArray("recommendations")
                val recs = (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    ModelFinderRecommendation(
                        modelId = o.optString("modelId"),
                        modelName = o.optString("modelName"),
                        reason = o.optString("reason"),
                        strengthTag = o.optString("strengthTag")
                    )
                }
                _uiState.update { it.copy(finderLoading = false, finderResults = recs) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("IntelligenceVM", "Model Finder failed", e)
                _uiState.update {
                    it.copy(finderLoading = false, finderError = e.localizedMessage ?: "No se pudo evaluar el catálogo.")
                }
            }
        }
    }

    fun compareModels(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        val left = _uiState.value.selectedModel
        val right = _uiState.value.compareModel

        viewModelScope.launch {
            _uiState.update { it.copy(comparisonLoading = true, errorMessage = null) }
            try {
                suspend fun runSingle(model: AiModelDescriptor): Pair<String, String> {
                    val start = System.currentTimeMillis()
                    return if (model.provider == "firebase_ai") {
                        var out = ""
                        container.geminiAi.streamChat(
                            modelId = model.id,
                            systemPrompt = "Responde de forma clara y estructurada.",
                            history = emptyList(),
                            userMessage = clean
                        ).collect { out = it }
                        val ms = System.currentTimeMillis() - start
                        out to "${ms}ms · Gemini integrado"
                    } else {
                        if (!SecretsConfig.isOpenRouterConfigured) {
                            throw IllegalStateException("Agrega tu OpenRouter API Key en Llaves para comparar ${model.name}.")
                        }
                        val res = container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                            model = model,
                            history = emptyList(),
                            userPrompt = clean,
                            attachedBitmaps = emptyList(),
                            temperature = _uiState.value.temperature,
                            maxTokens = _uiState.value.maxTokens,
                            allowAutonomousTavilyTool = false,
                            canAffordSearchTokens = { false },
                            onToolStatus = {}
                        )
                        val ms = System.currentTimeMillis() - start
                        res.content to "${ms}ms · ${res.totalTokens} tok · $${"%.5f".format(res.estimatedCostUsd)}"
                    }
                }

                val (lText, lMeta) = runSingle(left)
                val (rText, rMeta) = runSingle(right)
                _uiState.update {
                    it.copy(
                        comparisonLoading = false,
                        comparisonResult = ModelComparisonResult(
                            prompt = clean,
                            leftModelName = left.name,
                            leftResponse = lText,
                            leftMeta = lMeta,
                            rightModelName = right.name,
                            rightResponse = rText,
                            rightMeta = rMeta
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(comparisonLoading = false, errorMessage = e.localizedMessage ?: "Error en comparación.")
                }
            }
        }
    }

    fun bookmarkConversation(conv: IntelligenceConversation) {
        if (currentUserId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Inicia sesión en Cuenta (ORBIT ID) para guardar en Colecciones.") }
            return
        }
        viewModelScope.launch {
            container.firestoreRepo.addToCollection(
                pillar = "intelligence",
                refId = conv.id,
                title = conv.title,
                subtitle = "${conv.modelName} · ${conv.messageCount} mensajes"
            )
        }
    }

    private fun buildTavilyGroundedPrompt(query: String, result: TavilyExecutionResult): String = buildString {
        appendLine("Consulta del usuario: $query")
        appendLine("Modalidad Tavily ejecutada: ${result.mode.command} (consumo real: ${result.actualTokensConsumed} tokens de búsqueda).")
        if (result.answerSummary.isNotBlank()) {
            appendLine("Síntesis preliminar Tavily: ${result.answerSummary}")
        }
        appendLine("Fuentes web recuperadas:")
        result.sources.forEachIndexed { idx, src ->
            appendLine("[${idx + 1}] Título: ${src.title}")
            appendLine("URL: ${src.url}")
            appendLine("Fragmento: ${src.snippet}")
            if (src.extractedContent.isNotBlank()) {
                appendLine("Contenido extraído: ${src.extractedContent.take(1500)}")
            }
            appendLine()
        }
        if (result.mode == TavilySearchMode.INVESTIGACION) {
            appendLine("Instrucción especial @investigación: Produce un informe estructurado con secciones claras, sintetiza múltiples aspectos, señala discrepancias entre fuentes, distingue hechos verificados de interpretaciones y comunica cualquier incertidumbre.")
        } else if (result.mode == TavilySearchMode.EXHAUSTIVO) {
            appendLine("Instrucción especial @exhaustivo: Compara las distintas fuentes recuperadas y ofrece una respuesta completa citando [1], [2], etc.")
        } else {
            appendLine("Responde de forma ágil y precisa citando las fuentes reales [1], [2], etc.")
        }
    }

    private fun encodeSourcesJson(sources: List<TavilySource>): String {
        val arr = JSONArray()
        sources.forEach { s ->
            arr.put(JSONObject().apply {
                put("title", s.title)
                put("url", s.url)
                put("snippet", s.snippet.take(240))
            })
        }
        return arr.toString()
    }

    companion object {
        fun provideFactory(container: OrbitContainer, userId: String?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { IntelligenceViewModel(container, userId) }
            }
    }
}

fun parseMessageSources(sourcesJson: String): List<TavilySource> {
    if (sourcesJson.isBlank() || sourcesJson == "[]") return emptyList()
    return runCatching {
        val arr = JSONArray(sourcesJson)
        (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            TavilySource(
                title = o.optString("title", "Fuente"),
                url = o.optString("url", ""),
                snippet = o.optString("snippet", "")
            )
        }
    }.getOrDefault(emptyList())
}
