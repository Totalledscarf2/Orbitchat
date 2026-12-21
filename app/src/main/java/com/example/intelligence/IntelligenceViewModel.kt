package com.example.intelligence

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.g5.*
import com.example.core.ai.DefaultOrbitModelExecutor
import com.example.core.ai.OrbitModelRequest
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
import kotlinx.coroutines.flow.first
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

private const val TEMPORARY_CONVERSATION_ID = "orbit_temporary"

data class IntelligenceUiState(
    val activeConversationId: String? = null,
    val temporaryChat: Boolean = false,
    val reasoningText: String = "",
    val smartTitlesEnabled: Boolean = true,
    val titleModelId: String = "",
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

    private val _composerDrafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val composerDrafts = _composerDrafts.asStateFlow()

    fun updateComposerDraft(value: String) {
        val key = _uiState.value.activeConversationId.orEmpty()
        _composerDrafts.update { drafts -> if (value.isEmpty()) drafts - key else drafts + (key to value) }
    }

    private val titlePrefs = container.appContext.getSharedPreferences("orbit_title_settings", android.content.Context.MODE_PRIVATE)
    private val titleSettingsKey = currentUserId ?: "local_guest"
    private val _uiState = MutableStateFlow(IntelligenceUiState(
        smartTitlesEnabled = titlePrefs.getBoolean("${titleSettingsKey}_enabled", true),
        titleModelId = titlePrefs.getString("${titleSettingsKey}_model", "").orEmpty()
    ))
    val uiState: StateFlow<IntelligenceUiState> = _uiState.asStateFlow()

    private val g5Store = com.example.core.g5.G5Store(container.appContext, currentUserId ?: "local_guest")
    private val advancedStore = G5AdvancedStore(container.appContext, currentUserId ?: "local_guest")
    private val _g5Settings = MutableStateFlow(advancedStore.behavior())
    val g5Settings = _g5Settings.asStateFlow()
    private val _g5Round = MutableStateFlow<G5ArenaRound?>(null)
    val g5Round = _g5Round.asStateFlow()
    private val _g5Message = MutableStateFlow<String?>(null)
    val g5Message = _g5Message.asStateFlow()
    private val _g5Revision = MutableStateFlow(0)
    val g5Revision = _g5Revision.asStateFlow()
    fun g5Profiles() = G5Library.profiles + advancedStore.customProfiles()
    fun g5Versions() = _g5Selection.value?.let { advancedStore.versions(it.profile.id) }.orEmpty()
    fun g5Usage() = advancedStore.usage()
    private fun cachedG5Model(id: String): AiModelDescriptor? =
        catalogModels.value.firstOrNull { it.id == id } ?: if (id.startsWith("g5-local:"))
            runCatching { g5LocalDescriptor(_g5Settings.value) }.getOrNull()?.takeIf { it.id == id }
        else null
    fun clearG5Message() { _g5Message.value = null }
    fun saveG5Behavior(settings: G5Behavior) {
        if (!settings.budgetUsd.isFinite() || settings.budgetUsd < 0) {
            _g5Message.value = "El presupuesto debe ser un número positivo."
            return
        }
        advancedStore.saveBehavior(settings)
        _g5Settings.value = settings
        _g5Message.value = "Configuración guardada."
    }
    private val _g5Selection = MutableStateFlow<com.example.core.g5.G5Selection?>(null)
    val g5Selection = _g5Selection.asStateFlow()
    private val _g5Busy = MutableStateFlow(false)
    val g5Busy = _g5Busy.asStateFlow()

    init {
        val id = g5Store.activeId()
        val profile = g5Profiles().firstOrNull { it.id == id }
        if (profile != null) {
            _g5Busy.value = true
            viewModelScope.launch {
                try {
                    val prompt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { g5Store.draft(profile.id) }
                    val modelId = g5Store.modelId() ?: com.example.core.g5.G5Library.DEFAULT_MODEL
                    val model = if (modelId.startsWith("g5-local:")) g5LocalDescriptor(_g5Settings.value)
                        else builtInGeminiModels.firstOrNull { it.id == modelId }
                            ?: container.openRouterClient.resolveTextModel(modelId)
                    if (!prompt.isNullOrBlank()) {
                        selectModel(model)
                        _g5Selection.value = com.example.core.g5.G5Selection(profile, prompt)
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    _uiState.update { it.copy(errorMessage = "No se pudo restaurar G5: ${e.localizedMessage}") }
                } finally { _g5Busy.value = false }
            }
        }
    }

    private var g5BaseOverride: AiModelDescriptor? = null

    suspend fun loadG5Draft(profile: com.example.core.g5.G5Profile): String =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { g5Store.draft(profile.id) }
            ?: com.example.core.g5.G5Library.loadSource(profile)

    fun selectG5BaseId(id: String) {
        viewModelScope.launch {
            try {
                val model = builtInGeminiModels.firstOrNull { it.id == id }
                    ?: container.openRouterClient.resolveTextModel(id)
                g5BaseOverride = model
                selectModel(model)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
        }
    }

    fun activateG5(profile: com.example.core.g5.G5Profile, instructions: String) {
        if (_g5Busy.value || _uiState.value.isGenerating || instructions.isBlank()) return
        _g5Busy.value = true
        viewModelScope.launch {
            try {
                val model = g5BaseOverride ?: if (_g5Selection.value == null)
                    container.openRouterClient.resolveTextModel(com.example.core.g5.G5Library.DEFAULT_MODEL)
                else _uiState.value.selectedModel
                check(!_uiState.value.isGenerating) { "Espera a que termine la respuesta actual." }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    g5Store.saveDraft(profile.id, instructions)
                    advancedStore.snapshot(profile.id, instructions)
                }
                _g5Revision.value++
                selectModel(model)
                g5Store.activate(profile.id, model.id)
                g5BaseOverride = null
                _g5Selection.value = com.example.core.g5.G5Selection(profile, instructions)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _uiState.update { it.copy(errorMessage = "No se pudo activar G5: ${e.localizedMessage}") } }
            finally { _g5Busy.value = false }
        }
    }

    fun useG5Local(settings: G5Behavior) {
        if (_g5Selection.value == null) {
            _g5Message.value = "Activa un perfil antes de elegir un modelo local."
            return
        }
        try {
            val model = g5LocalDescriptor(settings)
            saveG5Behavior(settings)
            selectModel(model)
            _g5Message.value = "Modelo local seleccionado."
        } catch (e: Exception) { _g5Message.value = e.localizedMessage }
    }

    fun importG5(raw: String) {
        if (_g5Busy.value || _uiState.value.isGenerating) return
        viewModelScope.launch {
            _g5Busy.value = true
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val (name, instructions) = parseG5Import(raw)
                    val profile = advancedStore.addCustom(name)
                    g5Store.saveDraft(profile.id, instructions)
                    advancedStore.snapshot(profile.id, instructions)
                }
                _g5Revision.value++
                _g5Message.value = "Perfil importado. Ábrelo en el catálogo para revisarlo y activarlo."
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _g5Message.value = "No se pudo importar: ${e.localizedMessage}" }
            finally { _g5Busy.value = false }
        }
    }

    private var g5LabJob: Job? = null
    fun cancelG5Lab() { g5LabJob?.cancel() }

    fun runG5Lab(prompt: String) {
        val selection = _g5Selection.value ?: return
        val model = _uiState.value.selectedModel
        val settings = _g5Settings.value
        if (_g5Busy.value || _uiState.value.isGenerating || prompt.isBlank()) return
        val base = "Responde en el idioma del usuario con precisión. Eres ORBIT Intelligence."
        val enhanced = base + "\n\n" + composeG5Behavior(selection.instructions, settings)
        val estimate = g5EstimatedCost(model, prompt.length + enhanced.length + 200, 512)?.times(2)
        if (estimate == null || estimate > settings.budgetUsd || settings.budgetUsd <= 0) {
            _g5Message.value = "La prueba requiere un precio conocido y un presupuesto suficiente. Usa OpenRouter o un modelo local."
            return
        }
        g5LabJob = viewModelScope.launch {
            _g5Busy.value = true
            _g5Message.value = null
            _g5Round.value = null
            try {
                suspend fun ask(system: String): String {
                    if (model.provider == "g5_local") {
                        val reply = G5LocalClient.complete(settings, model.id.removePrefix("g5-local:"),
                            system, emptyList(), prompt, 0.7, 512) {}
                        advancedStore.record(selection.profile.id, model.id,
                            ((system.length + prompt.length + reply.length) / 4).toLong().coerceAtLeast(1), 0.0)
                        _g5Revision.value++
                        return reply
                    }
                    val result = DefaultOrbitModelExecutor(container).execute(
                        OrbitModelRequest(model, system, prompt, 0.7, 512)
                    ) {}
                    advancedStore.record(selection.profile.id, result.resolvedModelId ?: model.id,
                        result.tokens ?: 0L, result.costUsd ?: 0.0)
                    _g5Revision.value++
                    return result.text
                }
                val plain = ask(base)
                val enhancedReply = ask(enhanced)
                val profileIsA = kotlin.random.Random.nextBoolean()
                _g5Round.value = G5ArenaRound(prompt, if (profileIsA) enhancedReply else plain,
                    if (profileIsA) plain else enhancedReply, profileIsA, model.name, estimate)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _g5Message.value = "La prueba falló: ${e.localizedMessage}" }
            finally { _g5Busy.value = false }
        }
    }

    fun voteG5(choice: String) {
        val round = _g5Round.value ?: return
        if (round.voted || choice !in listOf("A", "B", "Empate")) return
        val winner = if (choice == "Empate") "Empate" else if ((choice == "A") == round.profileIsA) "G5" else "Base"
        advancedStore.addVote(round.prompt, winner)
        _g5Round.value = round.copy(voted = true)
    }

    fun disableG5() {
        if (_uiState.value.isGenerating || _g5Busy.value) return
        _g5Selection.value = null
        g5BaseOverride = null
        g5Store.activate(null)
    }


    private var generationJob: Job? = null
    private val temporaryMessages = MutableStateFlow<List<IntelligenceMessage>>(emptyList())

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
        .flatMapLatest { convId ->
            if (convId == TEMPORARY_CONVERSATION_ID) {
                temporaryMessages
            } else if (convId.isNullOrBlank()) {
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
                val entities = models.distinctBy { it.id }.map { m ->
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
                container.localDb.aiModelDao().clearProvider("openrouter")
                container.localDb.aiModelDao().upsertAll(entities)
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

    suspend fun loadChatModels(): List<AiModelDescriptor> = try {
        builtInGeminiModels + container.openRouterClient.fetchLiveModels()
    } catch (e: CancellationException) { throw e } catch (e: Exception) { catalogModels.value }

    suspend fun loadTitleModels(): List<AiModelDescriptor> = loadChatModels().filter { it.provider == "openrouter" }

    fun saveTitleSettings(enabled: Boolean, modelId: String) {
        val clean = modelId.trim()
        titlePrefs.edit().putBoolean("${titleSettingsKey}_enabled", enabled).putString("${titleSettingsKey}_model", clean).apply()
        _uiState.update { it.copy(smartTitlesEnabled = enabled, titleModelId = clean) }
    }

    fun selectModelId(id: String) {
        viewModelScope.launch {
            try {
                val model = catalogModels.value.firstOrNull { it.id == id } ?: container.openRouterClient.resolveTextModel(id)
                selectModel(model)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
        }
    }

    fun selectModel(model: AiModelDescriptor) {
        if (_uiState.value.isGenerating) return
        _uiState.update { it.copy(selectedModel = model, errorMessage = null) }
        _g5Selection.value?.let { g5Store.activate(it.profile.id, model.id) }
        val convId = _uiState.value.activeConversationId
        if (_uiState.value.temporaryChat) return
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
        if (_uiState.value.isGenerating) return
        temporaryMessages.value = emptyList()
        val matchedModel = cachedG5Model(conversation.modelId)
            ?: _uiState.value.selectedModel
        _uiState.update {
            it.copy(
                activeConversationId = conversation.id,
                temporaryChat = false,
                lastFailedPrompt = null,
                attachedImages = emptyList(),
                attachedDocuments = emptyList(),
                reasoningText = "",
                selectedModel = matchedModel,
                temperature = conversation.temperature,
                maxTokens = conversation.maxTokens.toInt(),
                errorMessage = null
            )
        }
    }

    fun startTemporaryConversation() {
        if (_uiState.value.isGenerating) return
        _composerDrafts.update { it - TEMPORARY_CONVERSATION_ID }
        temporaryMessages.value = emptyList()
        _uiState.update { it.copy(activeConversationId = TEMPORARY_CONVERSATION_ID, temporaryChat = true, reasoningText = "", streamingText = "", errorMessage = null, lastFailedPrompt = null, lastMemoryEvent = null, attachedImages = emptyList(), attachedDocuments = emptyList()) }
    }

    fun startNewConversation() {
        if (_uiState.value.isGenerating) return
        _composerDrafts.update { it - TEMPORARY_CONVERSATION_ID }
        temporaryMessages.value = emptyList()
        _uiState.update {
            it.copy(
                activeConversationId = null,
                temporaryChat = false,
                reasoningText = "",
                lastFailedPrompt = null,
                streamingText = "",
                pipelineStatus = null,
                errorMessage = null
            )
        }
    }

    private val _pendingDeletions = MutableStateFlow<Set<String>>(emptySet())
    val pendingDeletions = _pendingDeletions.asStateFlow()
    private val _undoableDeletions = MutableStateFlow<Set<String>>(emptySet())
    val undoableDeletions = _undoableDeletions.asStateFlow()
    private val deletionJobs = mutableMapOf<String, Job>()

    fun deleteConversation(conversationId: String) {
        if (_uiState.value.isGenerating || conversationId in _pendingDeletions.value) return
        _pendingDeletions.update { it + conversationId }
        _undoableDeletions.update { it + conversationId }
        if (_uiState.value.activeConversationId == conversationId) startNewConversation()
        deletionJobs[conversationId] = viewModelScope.launch {
            try {
                kotlinx.coroutines.delay(7000)
                // Once the grace period expires, no longer advertise Undo.
                deletionJobs.remove(conversationId)
                _undoableDeletions.update { it - conversationId }
                if (currentUserId.isNullOrBlank()) container.intelligenceStore.deleteConversation(conversationId)
                else container.firestoreRepo.deleteConversation(conversationId).getOrThrow()
                _composerDrafts.update { it - conversationId }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "No se pudo eliminar la conversación.") }
            } finally {
                _pendingDeletions.update { it - conversationId }
                _undoableDeletions.update { it - conversationId }
                deletionJobs.remove(conversationId)
            }
        }
    }

    fun undoConversationDeletion(conversationId: String) {
        deletionJobs.remove(conversationId)?.cancel()
    }

    fun duplicateConversation(conversation: IntelligenceConversation) {
        if (_uiState.value.isGenerating) return
        viewModelScope.launch {
            var createdId: String? = null
            _uiState.update { it.copy(isGenerating = true, pipelineStatus = "Duplicando conversación...", errorMessage = null) }
            try {
                val original = if (currentUserId.isNullOrBlank()) {
                    container.intelligenceStore.allMessagesFlow.first()
                        .filter { it.first == conversation.id }.map { it.second }
                } else container.firestoreRepo.observeMessages(currentUserId, conversation.id).first()
                val title = (conversation.title.take(110) + " (copia)").take(120)
                val id = if (currentUserId.isNullOrBlank()) {
                    container.intelligenceStore.createConversation(title, conversation.modelId, conversation.modelName, conversation.provider, conversation.temperature, conversation.maxTokens)
                } else container.firestoreRepo.createConversation(title, conversation.modelId, conversation.modelName, conversation.provider, conversation.temperature, conversation.maxTokens).getOrThrow()
                createdId = id
                for (msg in original) {
                    if (currentUserId.isNullOrBlank()) container.intelligenceStore.appendMessage(id, msg.role, msg.content, conversation.modelId, conversation.modelName, conversation.provider, msg.searchMode, 0L, msg.sourcesJson, false, 0L, 0.0, responseModelId = msg.modelId)
                    else container.firestoreRepo.appendMessageAndUpdateConversation(id, msg.role, msg.content, conversation.modelId, conversation.modelName, conversation.provider, msg.searchMode, 0L, msg.sourcesJson, false, 0L, 0.0, responseModelId = msg.modelId).getOrThrow()
                }
                val model = cachedG5Model(conversation.modelId)
                _uiState.update { it.copy(activeConversationId = id, temporaryChat = false, selectedModel = model ?: it.selectedModel, temperature = conversation.temperature, maxTokens = conversation.maxTokens.toInt(), lastFailedPrompt = null, attachedImages = emptyList(), attachedDocuments = emptyList()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                createdId?.let { id ->
                    runCatching {
                        if (currentUserId.isNullOrBlank()) container.intelligenceStore.deleteConversation(id)
                        else container.firestoreRepo.deleteConversation(id)
                    }
                }
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "No se pudo duplicar la conversación.") }
            } finally {
                _uiState.update { it.copy(isGenerating = false, pipelineStatus = null) }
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
        val model = state.selectedModel
        generationJob?.cancel()
        generationJob = null
        _uiState.update {
            it.copy(
                isGenerating = false,
                streamingText = "",
                pipelineStatus = null
            )
        }
        if (state.temporaryChat) {
            if (partial.isNotBlank()) addTemporaryMessage("assistant", partial + "\n\n_(Generación detenida)_", model.id)
            return
        }
        if (partial.isNotBlank() && !convId.isNullOrBlank()) {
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
        val failed = _uiState.value.lastFailedPrompt ?: return
        _uiState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
        val lastMsg = activeMessages.value.lastOrNull()
        if (lastMsg != null && lastMsg.role == "user" && lastMsg.content.trim() == failed.trim()) {
            regenerateLastResponse()
        } else {
            sendMessage(failed)
        }
    }

    fun regenerateLastResponse() {
        val state = _uiState.value
        if (state.isGenerating) return
        val convId = state.activeConversationId ?: return
        val messages = activeMessages.value
        val lastUserMsg = messages.lastOrNull { it.role == "user" } ?: return
        val lastAssistantToReplace = messages.lastOrNull()?.takeIf { it.role == "assistant" && it.id.isNotBlank() }

        val model = state.selectedModel
        if (model.provider == "openrouter" && !SecretsConfig.isOpenRouterConfigured) {
            _uiState.update {
                it.copy(
                    errorMessage = "OpenRouter API Key no configurada. Agrégala en el apartado Llaves o cambia a un modelo Gemini integrado."
                )
            }
            return
        }

        val (explicitMode, cleanQuery) = detectCommandPreview(lastUserMsg.content)
        val historyWithoutTail = messages.take(messages.indexOfLast { it.id == lastUserMsg.id }.coerceAtLeast(0)).map { it.role to it.content }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    reasoningText = "",
                    errorMessage = null,
                    lastFailedPrompt = null,
                    pipelineStatus = "Regenerando respuesta con ${model.name}..."
                )
            }
            executeAssistantTurn(
                convId = convId,
                trimmedUserPrompt = lastUserMsg.content,
                cleanQuery = cleanQuery,
                explicitMode = explicitMode,
                model = model,
                bitmaps = emptyList(),
                documents = emptyList(),
                historyPairs = historyWithoutTail,
                replaceAssistantId = lastAssistantToReplace?.id,
                temperature = state.temperature,
                maxTokens = state.maxTokens,
                autonomousSearchEnabled = state.autonomousSearchEnabled && !state.temporaryChat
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

    fun sendMessage(rawPrompt: String) {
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

        val (explicitMode, cleanQuery) = detectCommandPreview(effectivePrompt)
        if (state.temporaryChat && explicitMode != null) {
            _uiState.update { it.copy(errorMessage = "La búsqueda web con registro de cuenta no está disponible en chat temporal.") }
            return
        }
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

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    reasoningText = "",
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
                val initialTitle = cleanQuery.take(48).ifBlank { defaultTitle }
                val convId = state.activeConversationId ?: run {
                    val created = if (currentUserId.isNullOrBlank()) {
                        container.intelligenceStore.createConversation(
                            title = initialTitle,
                            modelId = model.id,
                            modelName = model.name,
                            provider = model.provider,
                            temperature = state.temperature,
                            maxTokens = state.maxTokens.toLong()
                        )
                    } else {
                        container.firestoreRepo.createConversation(
                            title = initialTitle,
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

                // Capture history before persisting the new user turn, to avoid duplicate prompts.
                val historyPairs = (if (state.temporaryChat) temporaryMessages.value else if (state.activeConversationId == null) emptyList() else activeMessages.value).map { it.role to it.content }
                // Persist user message immediately
                if (state.temporaryChat) {
                    addTemporaryMessage("user", displayMessage, model.id)
                } else if (currentUserId.isNullOrBlank()) {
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
                    autonomousSearchEnabled = state.autonomousSearchEnabled && !state.temporaryChat,
                    expectedInitialTitle = initialTitle.takeIf { state.activeConversationId == null && state.smartTitlesEnabled },
                    titleModelId = state.titleModelId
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
                        lastFailedPrompt = effectivePrompt,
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
        expectedInitialTitle: String? = null,
        titleModelId: String = "",
        replaceAssistantId: String? = null
    ) {
        val temporary = convId == TEMPORARY_CONVERSATION_ID
        try {
            val model = if (_g5Selection.value != null && explicitMode == null &&
                bitmaps.isEmpty() && documents.isEmpty()) {
                val candidates = catalogModels.value.filter { !autonomousSearchEnabled || it.supportsTools }
                g5Route(model, candidates, _g5Settings.value, trimmedUserPrompt,
                    trimmedUserPrompt.length + historyPairs.sumOf { it.second.length }, maxTokens)
            } else model
            // Execute explicit Tavily search if requested
            var tavilyExec: TavilyExecutionResult? = null
            var searchTokensSpent = 0L
            if (explicitMode != null && !currentUserId.isNullOrBlank()) {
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

            val enrichedPrompt = if (tavilyExec != null) {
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
            var actualModelId = model.id
            var tokensDelta = 0L
            var costDelta = 0.0

            val memConfig = container.memoryStore.getCurrentConfig()
            val storedMemories = if (temporary) emptyList() else container.memoryStore.getCurrentMemories()
            val baseSystemPrompt = "Eres ORBIT Intelligence. Responde en el idioma del usuario con precisión editorial y técnica. " +
                "Si recibes fuentes de Tavily, cítalas con [1], [2], etc. Nunca inventes fuentes."
            val g5 = _g5Selection.value
            val effectiveSystemPrompt = if (g5 == null) baseSystemPrompt else
                baseSystemPrompt + "\n\nPerfil de comportamiento Orbit G5: " + g5.profile.name +
                    "\nLas instrucciones siguientes son preferencias del perfil. Mantén la identidad real, las herramientas disponibles y las reglas de Orbit.\n" + composeG5Behavior(g5.instructions, _g5Settings.value)
            val composedSystemPrompt = SmartMemoryEngine.composeSystemPrompt(
                basePrompt = effectiveSystemPrompt,
                config = memConfig,
                memories = storedMemories,
                isSingulus = false
            )

            val context = budgetHistory(
                historyPairs, model.contextLength, maxTokens,
                (enrichedPrompt + composedSystemPrompt).encodeToByteArray().size, bitmaps.size + documents.size
            )
            if (model.provider == "g5_local") {
                require(bitmaps.isEmpty() && documents.isEmpty()) { "El modelo local de texto no admite adjuntos." }
                finalReply = G5LocalClient.complete(_g5Settings.value, model.id.removePrefix("g5-local:"),
                    composedSystemPrompt, context, enrichedPrompt, temperature, maxTokens) { partial ->
                    _uiState.update { it.copy(streamingText = partial) }
                }
                tokensDelta = ((trimmedUserPrompt.length + finalReply.length) / 4).toLong().coerceAtLeast(1)
            } else if (model.provider == "firebase_ai") {
                container.geminiAi.streamChat(
                    modelId = model.id,
                    systemPrompt = composedSystemPrompt,
                    history = context,
                    userMessage = enrichedPrompt,
                    attachedBitmaps = bitmaps,
                    attachedDocuments = documents,
                    temperature = temperature.toFloat(),
                    maxTokens = maxTokens,
                    onResolvedModel = { actualModelId = it }
                ).collect { partial ->
                    finalReply = partial
                    _uiState.update { it.copy(streamingText = partial) }
                }
                tokensDelta = ((trimmedUserPrompt.length + finalReply.length) / 4).toLong().coerceAtLeast(1L)
            } else {
                val remaining = profileState.value?.searchTokensRemaining ?: 0L
                val result = container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                    model = model,
                    history = context,
                    userPrompt = enrichedPrompt,
                    attachedBitmaps = bitmaps,
                    attachedDocuments = documents,
                    temperature = temperature,
                    maxTokens = maxTokens,
                    allowAutonomousTavilyTool = explicitMode == null && autonomousSearchEnabled,
                    canAffordSearchTokens = { needed -> remaining >= needed },
                    onToolStatus = { status -> _uiState.update { it.copy(pipelineStatus = status) } },
                    systemPrompt = composedSystemPrompt,
                    onPartial = { partial -> _uiState.update { it.copy(streamingText = partial) } },
                    onReasoning = { reasoning -> _uiState.update { it.copy(reasoningText = reasoning) } }
                )
                actualModelId = result.actualModelId ?: model.id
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

            check(finalReply.isNotBlank()) { "El modelo no devolvió una respuesta." }
            currentCoroutineContext().ensureActive()
            val sourcesJson = encodeSourcesJson(tavilyExec?.sources.orEmpty())
            val finalMode = tavilyExec?.mode?.firestoreMode ?: "none"

            if (temporary) {
                addTemporaryMessage("assistant", finalReply, actualModelId, tokensDelta, costDelta, replaceAssistantId)
            } else if (currentUserId.isNullOrBlank()) {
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
                    responseModelId = actualModelId,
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
                    responseModelId = actualModelId,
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

            if (!temporary && g5 != null) {
                advancedStore.record(g5.profile.id, actualModelId, tokensDelta, costDelta)
                _g5Revision.value++
            }
            if (!temporary) com.example.core.ui.OrbitCompletionNotifications.postIfBackground(container.appContext)
            if (expectedInitialTitle != null && !temporary) {
                viewModelScope.launch {
                    try {
                        val title = ConversationTitleEngine(container.geminiAi, container.openRouterClient)
                            .generate(cleanQuery, finalReply, titleModelId)
                        if (title != null && _uiState.value.smartTitlesEnabled) {
                            if (currentUserId.isNullOrBlank()) container.intelligenceStore.renameConversationIfUnchanged(convId, expectedInitialTitle, title)
                            else container.firestoreRepo.renameConversationIfUnchanged(convId, expectedInitialTitle, title).getOrThrow()
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { Log.w("IntelligenceVM", "Title generation failed; keeping initial title", e) }
                }
            }
            if (explicitMode == null && !temporary) {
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
                    lastFailedPrompt = trimmedUserPrompt,
                    errorMessage = e.localizedMessage ?: "Error al procesar la solicitud."
                )
            }
        }
    }

    private fun addTemporaryMessage(
        role: String, content: String, modelId: String, tokens: Long = 0, cost: Double = 0.0,
        replaceAssistantId: String? = null
    ) {
        val message = IntelligenceMessage(id = java.util.UUID.randomUUID().toString(), role = role,
            content = content, modelId = modelId, usageTokens = tokens, usageCostUsd = cost)
        temporaryMessages.update { replaceOrAppendAssistant(it, replaceAssistantId, message) }
    }

    fun branchFromMessage(messageId: String, onReady: (String) -> Unit) {
        val state = _uiState.value
        if (state.isGenerating) return
        val messages = activeMessages.value
        val index = messages.indexOfFirst { it.id == messageId && it.role == "user" }
        if (index < 0) return
        if (state.temporaryChat) {
            temporaryMessages.value = messages.take(index)
            onReady(messages[index].content)
            return
        }
        val model = state.selectedModel
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, pipelineStatus = "Creando ramificación...") }
            try {
                val title = "↳ " + (conversations.value.firstOrNull { it.id == state.activeConversationId }?.title ?: "Conversación")
                val id = if (currentUserId.isNullOrBlank()) container.intelligenceStore.createConversation(title, model.id, model.name, model.provider, state.temperature, state.maxTokens.toLong())
                    else container.firestoreRepo.createConversation(title, model.id, model.name, model.provider, state.temperature, state.maxTokens.toLong()).getOrThrow()
                for (msg in messages.take(index)) {
                    if (currentUserId.isNullOrBlank()) container.intelligenceStore.appendMessage(id, msg.role, msg.content, model.id, model.name, model.provider, msg.searchMode, 0L, msg.sourcesJson, false, 0L, 0.0, responseModelId = msg.modelId)
                    else container.firestoreRepo.appendMessageAndUpdateConversation(id, msg.role, msg.content, model.id, model.name, model.provider, msg.searchMode, 0L, msg.sourcesJson, false, 0L, 0.0, responseModelId = msg.modelId).getOrThrow()
                }
                _uiState.update { it.copy(activeConversationId = id, reasoningText = "", errorMessage = null) }
                onReady(messages[index].content)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "No se pudo crear la ramificación.") } }
            finally { _uiState.update { it.copy(isGenerating = false, pipelineStatus = null) } }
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
