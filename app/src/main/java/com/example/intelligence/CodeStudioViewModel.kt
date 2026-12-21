package com.example.intelligence

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.atelier.AestheticPackage
import com.example.core.OrbitContainer
import com.example.core.ai.DefaultOrbitModelExecutor
import com.example.core.ai.OrbitModelRequest
import com.example.core.local.OrbitCodeApp
import com.example.core.local.OrbitCodeAppVersion
import com.example.core.local.CodeAgentTurn
import com.example.core.local.CodeProjectFiles
import com.example.core.local.projectFiles
import org.json.JSONArray
import org.json.JSONObject
import com.example.core.network.AiModelDescriptor
import com.example.core.network.SecretsConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.core.firebase.CodeCloudSnapshot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CodeStudioUiState(
    val selectedAppId: String? = null,
    val workspaceTab: Int = 0, // Preview, files, versions, agent, doctor, pro
    val contextFiles: Set<String>? = null,
    val includeAgentHistory: Boolean = true,
    val selectedModel: AiModelDescriptor = builtInGeminiModels.first(),
    val inheritActiveAesthetic: Boolean = true,
    val temperature: Double = 0.25,
    val maxTokens: Int = 8192,
    val isResolvingModel: Boolean = false,
    val modelUnavailable: Boolean = false,
    val isCommitting: Boolean = false,
    val isGenerating: Boolean = false,
    val streamingRawOutput: String = "",
    val generationStage: String? = null,
    val consoleErrors: List<String> = emptyList(),
    val previewReloadNonce: Int = 0,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val syncMessage: String? = null,
    val pendingSync: Int = 0,
    val isSyncing: Boolean = false,
    val generationStartedAt: Long = 0L,
    val canRetryGeneration: Boolean = false
)

class CodeStudioViewModel(
    private val container: OrbitContainer,
    private val currentUserId: String? = null
) : ViewModel() {

    private val _atelierHandoff = MutableStateFlow<AestheticPackage?>(null)
    val atelierHandoff = _atelierHandoff.asStateFlow()
    fun receiveAtelierHandoff(pkg: AestheticPackage) { _atelierHandoff.value = pkg }
    fun clearAtelierHandoff() { _atelierHandoff.value = null }

    private val prefs = container.appContext.getSharedPreferences("orbit_code_studio_settings", android.content.Context.MODE_PRIVATE)
    private val settingsScope = currentUserId ?: "local_guest"
    fun previewScope(appId: String): String = "$settingsScope:$appId"
    private fun settingsKey(appId: String?) = "$settingsScope:${appId ?: "new"}:"
    private val _uiState = MutableStateFlow(CodeStudioUiState())
    private var generationJob: Job? = null
    private data class RetryRequest(val appId: String?, val versionTime: Long?, val prompt: String, val aesthetic: AestheticPackage, val state: CodeStudioUiState)
    private var failedRequest: RetryRequest? = null

    fun retryLastGeneration() {
        val request = failedRequest ?: return
        val state = _uiState.value
        if (state.isGenerating || state.isResolvingModel || state.selectedAppId != request.appId) return
        val current = savedApps.value.firstOrNull { it.id == request.appId }
        if (request.appId != null && current?.updatedAtMillis != request.versionTime) {
            failedRequest = null
            _uiState.update { it.copy(canRetryGeneration = false, errorMessage = "La aplicación cambió desde el intento anterior. Vuelve a enviar la instrucción.") }
            return
        }
        if (state.selectedModel.id != request.state.selectedModel.id || state.temperature != request.state.temperature || state.maxTokens != request.state.maxTokens || state.inheritActiveAesthetic != request.state.inheritActiveAesthetic) {
            _uiState.update { it.copy(errorMessage = "Restablece el modelo y los parámetros anteriores para reintentar con el mismo contexto.") }
            return
        }
        if (request.appId == null) createNewApp(request.prompt, request.aesthetic)
        else iterateOnActiveApp(request.prompt, request.aesthetic)
    }

    private val executor = DefaultOrbitModelExecutor(container)
    private val workflow = CodeStudioWorkflow(executor)
    private val runStore = CodeStudioRunStore(container.appContext)
    private val _proRun = MutableStateFlow<CodeWorkflowRun?>(null)
    internal val proRun: StateFlow<CodeWorkflowRun?> = _proRun.asStateFlow()
    init {
        viewModelScope.launch {
            _uiState.map { it.selectedAppId }.distinctUntilChanged().collectLatest { id ->
                _proRun.value = null
                if (id != null) {
                    try { _proRun.value = runStore.latest(previewScope(id)) }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { _uiState.update { it.copy(errorMessage="No se pudo leer la ejecución Pro: ${e.localizedMessage.orEmpty()}") } }
                }
            }
        }
    }
    private var modelJob: Job? = null
    private var modelSelectionSequence = 0L
    val uiState: StateFlow<CodeStudioUiState> = _uiState.asStateFlow()

    private val uid = currentUserId?.takeIf { it.isNotBlank() }
    private val store = container.codeAppsStore
    private val syncMutex = Mutex()
    private val uploadMutex = Mutex()
    private var cloudJob: Job? = null
    private val _savedApps = MutableStateFlow<List<OrbitCodeApp>>(emptyList())
    val savedApps: StateFlow<List<OrbitCodeApp>> = _savedApps.asStateFlow()

    // The scoped database is the source of truth. Remote failures never replace
    // it with an empty list. Keep the last readable catalogue on local errors.
    init {
        viewModelScope.launch {
            store.observeRecords(uid).retryWhen { error, _ ->
                if (error is CancellationException) throw error
                _uiState.update { it.copy(errorMessage = "No se pudo leer Code Studio: ${error.localizedMessage.orEmpty()}. Se conserva el respaldo.") }
                delay(3000)
                true
            }.collect { rows ->
                _savedApps.value = rows.filterNot { it.deleted }.map { it.app }
                _uiState.update { it.copy(pendingSync = rows.count { row -> row.pending }) }
            }
        }
        uid?.let { startCloudObserver(it) }
    }

    private suspend fun cacheSnapshot(account: String, snapshot: CodeCloudSnapshot) {
        syncMutex.withLock {
            val known = store.records(account).map { it.app.id }.toSet()
            snapshot.records.filter { snapshot.authoritative || it.app.id !in known }.forEach { remote ->
                store.cacheRemote(account, remote.app, remote.token)
            }
            if (snapshot.authoritative) {
                snapshot.tombstones.forEach { (id, token) -> store.cacheTombstone(account, id, token) }
            }
        }
    }

    private fun startCloudObserver(account: String) {
        cloudJob?.cancel()
        cloudJob = viewModelScope.launch {
            try {
                container.firestoreRepo.observeCodeAppSnapshots(account).collect { snapshot ->
                    cacheSnapshot(account, snapshot)
                    if (snapshot.authoritative) {
                        // Do not erase an explicit error or conflict.
                        _uiState.update { state ->
                            if (state.pendingSync == 0) state.copy(syncMessage = snapshot.warning) else state
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
              catch (e: Exception) {
                _uiState.update { it.copy(syncMessage = "Sincronización no disponible. Los proyectos locales siguen accesibles. Puedes reintentar.") }
                // Older rules still allow the legacy collection to be read.
                // Never use an incomplete fallback listing to remove v2 data.
                try {
                    container.firestoreRepo.observeLegacyCodeAppSnapshots(account).collect { snapshot ->
                        syncMutex.withLock {
                            val known = store.records(account).map { it.app.id }.toSet()
                            snapshot.records.filter { it.app.id !in known }.forEach { store.cacheRemote(account, it.app, it.token) }
                        }
                    }
                } catch (cancel: CancellationException) { throw cancel }
                  catch (_: Exception) { /* The local catalogue remains available. */ }
            }
        }
    }

    fun recoverLegacyProjects() {
        val account = uid ?: return
        launchMutation {
            val recovered = store.records(null).filterNot { it.deleted }
            if (recovered.isEmpty()) {
                _uiState.update { it.copy(statusMessage = "No hay proyectos antiguos en este dispositivo.") }
                return@launchMutation
            }
            // Explicit user action; deterministic IDs make retries idempotent.
            syncMutex.withLock {
                val existing = store.records(account).map { it.app.id }.toSet()
                recovered.forEach { record ->
                    val id = "rec_" + com.example.core.local.codeStudioHash(record.app.id).take(48)
                    if (id !in existing) store.upsertApp(record.app.copy(id = id, title = record.app.title + " (Recuperada)"), account)
                }
            }
            _uiState.update { it.copy(statusMessage = "Copias recuperadas. Los originales siguen en el almacenamiento local.") }
            viewModelScope.launch { uploadMutex.withLock { syncPending(account) } }
        }
    }

    val hasAccount: Boolean get() = uid != null

    fun retrySync() {
        val account = uid ?: return
        if (_uiState.value.isSyncing || _uiState.value.isGenerating || _uiState.value.isCommitting) return
        startCloudObserver(account)
        viewModelScope.launch {
            uploadMutex.withLock { syncPending(account) }
        }
    }

    private suspend fun syncPending(account: String) {
        _uiState.update { it.copy(isSyncing = true) }
        try {
            val pending = store.records(account).filter { it.pending }
            val errors = mutableListOf<String>()
            for (record in pending) {
                val result = kotlinx.coroutines.withTimeoutOrNull(60_000L) {
                    container.firestoreRepo.syncCodeApp(account, record.app, record.baseToken, record.deleted)
                }
                if (result?.isSuccess == true) {
                    store.acknowledge(account, record, result.getOrNull())
                } else {
                    errors.add("${record.app.title}: ${result?.exceptionOrNull()?.localizedMessage ?: "sin respuesta de la nube"}")
                }
            }
            _uiState.update { it.copy(syncMessage = if (errors.isEmpty()) null else "Guardado local; pendientes de sincronizar: ${errors.joinToString("; ")}") }
        } catch (e: CancellationException) { throw e }
          catch (e: Exception) {
            _uiState.update { it.copy(syncMessage = "Sincronización pendiente: ${e.localizedMessage.orEmpty()}") }
        } finally {
            _uiState.update { it.copy(isSyncing = false) }
        }
    }

    private suspend fun persistApp(app: OrbitCodeApp, expected: OrbitCodeApp? = null) {
        syncMutex.withLock {
            store.upsertApp(app, uid, expected)
        }
        uid?.let { account -> viewModelScope.launch { uploadMutex.withLock { syncPending(account) } } }
    }

    private suspend fun removeApp(appId: String) {
        syncMutex.withLock {
            store.deleteApp(appId, uid)
        }
        uid?.let { account -> viewModelScope.launch { uploadMutex.withLock { syncPending(account) } } }
    }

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

    init { restoreSettings(null, builtInGeminiModels.first().id) }

    suspend fun loadModels(): List<AiModelDescriptor> = try {
        (builtInGeminiModels + container.openRouterClient.fetchLiveModels()).distinctBy { it.id }
    } catch (e: CancellationException) { throw e }
      catch (e: Exception) { catalogModels.value }

    fun selectModelId(id: String) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        val sequence = ++modelSelectionSequence
        val targetAppId = _uiState.value.selectedAppId
        modelJob?.cancel()
        modelJob = viewModelScope.launch {
            _uiState.update { it.copy(isResolvingModel = true, modelUnavailable = false) }
            try {
                val chosen = id.ifBlank { builtInGeminiModels.first().id }
                val model = builtInGeminiModels.firstOrNull { it.id == chosen }
                    ?: catalogModels.value.firstOrNull { it.id == chosen && it.modalityLabel.substringAfter("->", "").contains("text", true) }
                    ?: container.openRouterClient.resolveTextModel(chosen)
                currentCoroutineContext().ensureActive()
                if (sequence != modelSelectionSequence || targetAppId != _uiState.value.selectedAppId) return@launch
                _uiState.update { it.copy(selectedModel = model, modelUnavailable = false, errorMessage = null) }
                saveSettings(targetAppId, _uiState.value)
            } catch (e: CancellationException) { throw e }
              catch (e: Exception) {
                  if (sequence == modelSelectionSequence) _uiState.update { it.copy(modelUnavailable = true, errorMessage = "No se pudo cargar el modelo elegido. Selecciona otro: ${e.localizedMessage.orEmpty()}") }
              }
            finally { if (sequence == modelSelectionSequence) _uiState.update { it.copy(isResolvingModel = false) } }
        }
    }

    fun selectModel(model: AiModelDescriptor) = selectModelId(model.id)

    private fun saveSettings(appId: String?, state: CodeStudioUiState) {
        val key = settingsKey(appId)
        prefs.edit().putString(key + "model", state.selectedModel.id)
            .putFloat(key + "temperature", state.temperature.toFloat())
            .putInt(key + "maxTokens", state.maxTokens)
            .putBoolean(key + "inherit", state.inheritActiveAesthetic).apply()
    }

    private fun restoreSettings(appId: String?, defaultModelId: String) {
        val key = settingsKey(appId)
        _uiState.update { it.copy(
            temperature = prefs.getFloat(key + "temperature", 0.25f).toDouble().coerceIn(0.0, 1.5),
            maxTokens = prefs.getInt(key + "maxTokens", 8192).coerceIn(256, 65536),
            inheritActiveAesthetic = prefs.getBoolean(key + "inherit", true)
        ) }
        selectModelId(prefs.getString(key + "model", defaultModelId).orEmpty())
    }

    fun updateGenerationSettings(temperature: Double, maxTokens: Int, inherit: Boolean) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting || _uiState.value.isResolvingModel) return
        _uiState.update { it.copy(temperature = temperature.coerceIn(0.0, 1.5), maxTokens = maxTokens.coerceIn(256, 65536), inheritActiveAesthetic = inherit) }
        saveSettings(_uiState.value.selectedAppId, _uiState.value)
    }

    fun setInheritActiveAesthetic(inherit: Boolean) {
        val state = _uiState.value
        updateGenerationSettings(state.temperature, state.maxTokens, inherit)
    }

    fun stopGeneration() {
        if (!_uiState.value.isGenerating || _uiState.value.isCommitting) return
        _uiState.update { it.copy(generationStage = "Cancelando generación...") }
        generationJob?.cancel()
    }

    fun setWorkspaceTab(tab: Int) {
        _uiState.update { it.copy(workspaceTab = tab.coerceIn(0, 5)) }
    }

    fun openApp(appId: String, initialTab: Int = 0) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        val app = savedApps.value.firstOrNull { it.id == appId } ?: return
        _uiState.update {
            it.copy(
                selectedAppId = appId,
                contextFiles = prefs.getStringSet(settingsKey(appId) + "contextFiles", null)?.toSet(),
                includeAgentHistory = prefs.getBoolean(settingsKey(appId) + "agentHistory", true),
                workspaceTab = initialTab.coerceIn(0, 5),
                consoleErrors = emptyList(),
                errorMessage = null,
                statusMessage = null
            )
        }
        restoreSettings(appId, app.modelId)
    }

    fun closeWorkspaceToMyApps() {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        _uiState.update {
            it.copy(
                selectedAppId = null,
                contextFiles = null,
                includeAgentHistory = true,
                workspaceTab = 0,
                consoleErrors = emptyList(),
                errorMessage = null
            )
        }
        restoreSettings(null, builtInGeminiModels.first().id)
    }

    fun reloadPreview() {
        _uiState.update {
            it.copy(
                consoleErrors = emptyList(),
                previewReloadNonce = it.previewReloadNonce + 1
            )
        }
    }

    fun reportConsoleError(message: String) {
        val clean = message.trim().take(1000)
        if (clean.isBlank()) return
        _uiState.update { state ->
            if (clean in state.consoleErrors) state
            else state.copy(consoleErrors = (state.consoleErrors + clean).takeLast(100))
        }
    }

    fun clearNotices() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun createNewApp(rawPrompt: String, activeAesthetic: AestheticPackage) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank() || _uiState.value.isGenerating || _uiState.value.isCommitting || _uiState.value.isResolvingModel || _uiState.value.modelUnavailable) return

        val state = _uiState.value
        val model = state.selectedModel
        if (model.provider == "openrouter" && !SecretsConfig.isOpenRouterConfigured) {
            _uiState.update {
                it.copy(errorMessage = "OpenRouter API Key no configurada. Agrégala en Llaves o cambia a Gemini integrado.")
            }
            return
        }

        failedRequest = null
        val retryRequest = RetryRequest(null, null, prompt, activeAesthetic, state)
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    generationStartedAt = android.os.SystemClock.elapsedRealtime(),
                    canRetryGeneration = false,
                    isCommitting = false,
                    streamingRawOutput = "",
                    generationStage = "Construyendo app con ${model.name}...",
                    errorMessage = null,
                    statusMessage = null,
                    consoleErrors = emptyList()
                )
            }

            try {
                val systemPrompt = buildCodeStudioSystemPrompt(
                    activeAesthetic = activeAesthetic,
                    inheritAesthetic = state.inheritActiveAesthetic
                )
                val userPrompt = "Crea un proyecto web completo, con index.html y archivos CSS/JS separados cuando proceda. Solicitud del usuario:\n$prompt"
                val generation = executeModelGeneration(model, systemPrompt, userPrompt, state.temperature, state.maxTokens)
                val parsed = CodeProposal.parse(generation.text, emptyMap(), prompt.take(42))
                require(parsed.operations.none { CodeProjectFiles.isBinary(it.path) }) { "El agente solo puede crear archivos de texto y SVG." }
                var files = CodeProposal.apply(emptyMap(), parsed, parsed.operations.map { it.path }.toSet())
                if (state.inheritActiveAesthetic) {
                    files = files + (ATELIER_CSS_PATH to atelierCss(activeAesthetic)) +
                        (CodeProjectFiles.ENTRY to linkAtelierCss(files.getValue(CodeProjectFiles.ENTRY)))
                    CodeProjectFiles.validate(files)
                }
                val html = files.getValue(CodeProjectFiles.ENTRY)
                val extras = files - CodeProjectFiles.ENTRY

                val now = System.currentTimeMillis()
                val newId = "app_" + java.util.UUID.randomUUID().toString()
                val v1 = OrbitCodeAppVersion(
                    versionNumber = 1,
                    prompt = prompt,
                    summary = parsed.summary,
                    htmlCode = html,
                    timestampMillis = now,
                    requestedModelId = model.id,
                    resolvedModelId = generation.resolvedModelId,
                    usageTokens = generation.tokens,
                    tokensEstimated = generation.tokensEstimated,
                    estimatedCostUsd = generation.costUsd,
                    elapsedMillis = generation.elapsedMillis,
                    files = extras
                )
                val app = OrbitCodeApp(
                    id = newId,
                    title = parsed.title,
                    description = prompt,
                    htmlCode = html,
                    modelId = model.id,
                    modelName = model.name,
                    aestheticName = if (state.inheritActiveAesthetic) activeAesthetic.name else "Personalizada",
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    versions = listOf(v1),
                    files = extras,
                    agentHistory = listOf(CodeAgentTurn("user", prompt), CodeAgentTurn("assistant", planAndSummary(parsed)))
                )

                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isCommitting = true, generationStage = "Guardando aplicación...") }
                persistApp(app)
                saveSettings(newId, state)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingRawOutput = "",
                        generationStage = null,
                        selectedAppId = newId,
                        contextFiles = null,
                        includeAgentHistory = true,
                        workspaceTab = 0,
                        consoleErrors = emptyList(),
                        previewReloadNonce = it.previewReloadNonce + 1,
                        statusMessage = "\"${app.title}\" creada y lista en vista previa."
                    )
                }

            } catch (e: CancellationException) {
                _uiState.update { it.copy(statusMessage = "Generación cancelada.") }
                throw e
            } catch (e: Exception) {
                if (!_uiState.value.isCommitting) failedRequest = retryRequest
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        canRetryGeneration = failedRequest != null,
                        generationStage = null,
                        errorMessage = e.localizedMessage ?: "No se pudo generar la aplicación."
                    )
                }
            } finally {
                _uiState.update { it.copy(isGenerating = false, isCommitting = false, generationStage = null, streamingRawOutput = "") }
            }
        }
    }

    private fun activeProject(): OrbitCodeApp? =
        savedApps.value.firstOrNull { it.id == _uiState.value.selectedAppId }

    private fun planAndSummary(proposal: CodeProposal): String = buildString {
        if (proposal.plan.isNotEmpty()) {
            appendLine("Plan:")
            proposal.plan.forEach { appendLine("• $it") }
        }
        append(proposal.summary)
    }

    fun setContextFile(path: String, included: Boolean) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        val files = activeProject()?.projectFiles()?.keys ?: return
        if (path !in files) return
        val selected = _uiState.value.contextFiles ?: files
        val updated = if (included) selected + path else selected - path
        _uiState.update { it.copy(contextFiles = updated) }
        prefs.edit().putStringSet(settingsKey(activeProject()?.id) + "contextFiles", updated).apply()
    }

    fun setIncludeAgentHistory(include: Boolean) {
        if (!_uiState.value.isGenerating) {
            _uiState.update { it.copy(includeAgentHistory = include) }
            prefs.edit().putBoolean(settingsKey(activeProject()?.id) + "agentHistory", include).apply()
        }
    }

    fun saveAgentInstructions(instructions: String) {
        val app = activeProject() ?: return
        launchMutation {
            require(instructions.length <= 12_000) { "Las instrucciones admiten hasta 12.000 caracteres." }
            persistApp(app.copy(agentInstructions = instructions, updatedAtMillis = System.currentTimeMillis()), app)
        }
    }

    fun iterateOnActiveApp(rawInstruction: String, activeAesthetic: AestheticPackage) {
        val instruction = rawInstruction.trim()
        val app = activeProject() ?: return
        val state = _uiState.value
        if (instruction.isBlank() || state.isGenerating || state.isCommitting || state.isResolvingModel || state.modelUnavailable) return
        if (app.pendingProposal != null) {
            _uiState.update { it.copy(workspaceTab = 3, errorMessage = "Aprueba o descarta la propuesta pendiente antes de hacer otra solicitud.") }
            return
        }
        val model = state.selectedModel
        if (model.provider == "openrouter" && !SecretsConfig.isOpenRouterConfigured) {
            _uiState.update { it.copy(errorMessage = "OpenRouter API Key no configurada.") }
            return
        }
        failedRequest = null
        val retryRequest = RetryRequest(app.id, app.updatedAtMillis, instruction, activeAesthetic, state)
        _uiState.update { it.copy(
            isGenerating = true, generationStartedAt = android.os.SystemClock.elapsedRealtime(),
            canRetryGeneration = false, workspaceTab = 3, streamingRawOutput = "",
            generationStage = "Preparando propuesta con ${model.name}…", errorMessage = null, statusMessage = null
        ) }
        generationJob = viewModelScope.launch {
            try {
                val files = app.projectFiles()
                val included = (state.contextFiles ?: files.keys).filterNot { CodeProjectFiles.isBinary(it) }.toSet()
                val systemPrompt = buildCodeStudioSystemPrompt(activeAesthetic, state.inheritActiveAesthetic)
                val context = JSONObject().apply {
                    put("instructions", app.agentInstructions)
                    put("request", instruction)
                    put("fileNames", JSONArray(files.keys.sorted()))
                    put("selectedFiles", CodeProjectFiles.asJson(files.filterKeys { it in included }))
                    if (state.includeAgentHistory) put("conversation", JSONArray(app.agentHistory.map { it.toJson() }))
                    put("task", "Analiza primero, devuelve un plan y operaciones únicamente para los archivos necesarios. Si solo se pide una explicación, usa operations vacío. No inventes el contenido de archivos excluidos.")
                }
                val generation = executeModelGeneration(model, systemPrompt, context.toString(), state.temperature, state.maxTokens)
                val parsed = CodeProposal.parse(generation.text, files, app.title).copy(
                    requestedModel = model.id, resolvedModel = generation.resolvedModelId,
                    tokens = generation.tokens, tokensEstimated = generation.tokensEstimated,
                    cost = generation.costUsd, elapsed = generation.elapsedMillis, prompt = instruction
                )
                require(parsed.operations.all { !CodeProjectFiles.isBinary(it.path) && (it.action == "create" || it.path in included) }) {
                    "La propuesta modifica archivos excluidos del contexto. Inclúyelos y vuelve a intentarlo."
                }
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isCommitting = true, generationStage = "Guardando propuesta…") }
                persistApp(app.copy(
                    agentHistory = app.agentHistory + CodeAgentTurn("user", instruction) + CodeAgentTurn("assistant", planAndSummary(parsed)),
                    pendingProposal = parsed.encode().takeIf { parsed.operations.isNotEmpty() },
                    updatedAtMillis = System.currentTimeMillis()
                ), app)
                _uiState.update { it.copy(statusMessage = if (parsed.operations.isEmpty()) "Respuesta guardada." else "Revisa ${parsed.operations.size} cambios antes de aplicarlos.") }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(statusMessage = "Generación cancelada. No se aplicaron cambios.") }
                throw e
            } catch (e: Exception) {
                if (!_uiState.value.isCommitting) failedRequest = retryRequest
                _uiState.update { it.copy(
                    canRetryGeneration = failedRequest != null,
                    errorMessage = e.localizedMessage ?: "No se pudo generar la propuesta."
                ) }
            } finally {
                _uiState.update { it.copy(isGenerating = false, isCommitting = false, streamingRawOutput = "", generationStage = null) }
            }
        }
    }

    fun applyProposal(selected: Set<String>) {
        val app = activeProject() ?: return
        val raw = app.pendingProposal ?: return
        if (selected.isEmpty()) return
        launchMutation {
            val proposal = CodeProposal.decode(raw)
            val result = CodeProposal.apply(app.projectFiles(), proposal, selected)
            val html = result.getValue(CodeProjectFiles.ENTRY)
            val extras = result - CodeProjectFiles.ENTRY
            val next = (app.versions.maxOfOrNull { it.versionNumber } ?: 0) + 1
            val now = System.currentTimeMillis()
            val revision = OrbitCodeAppVersion(next, proposal.prompt, proposal.summary, html, now,
                proposal.requestedModel.takeIf { it.isNotBlank() }, proposal.resolvedModel,
                proposal.tokens, proposal.tokensEstimated, proposal.cost, proposal.elapsed, extras)
            persistApp(app.copy(htmlCode = html, files = extras, updatedAtMillis = now,
                versions = app.versions + revision, pendingProposal = null,
                agentHistory = app.agentHistory + CodeAgentTurn("system", "Aplicados ${selected.size} de ${proposal.operations.size} archivos en v$next.")), app)
            _uiState.update { it.copy(workspaceTab = 0, consoleErrors = emptyList(), previewReloadNonce = it.previewReloadNonce + 1, statusMessage = "Cambios aprobados: v$next.") }
        }
    }

    fun discardProposal() {
        val app = activeProject() ?: return
        if (app.pendingProposal == null) return
        launchMutation {
            persistApp(app.copy(pendingProposal = null, updatedAtMillis = System.currentTimeMillis(),
                agentHistory = app.agentHistory + CodeAgentTurn("system", "Propuesta descartada sin modificar archivos.")), app)
            _uiState.update { it.copy(statusMessage = "Propuesta descartada.") }
        }
    }

    fun proposeAtelier(aesthetic: AestheticPackage) {
        val app = activeProject() ?: return
        if (app.pendingProposal != null) {
            _uiState.update { it.copy(workspaceTab = 3, errorMessage = "Resuelve la propuesta pendiente primero.") }
            return
        }
        launchMutation {
            val base = app.projectFiles()
            val html = linkAtelierCss(app.htmlCode)
            val ops = buildList {
                add(CodeFileOperation(if (ATELIER_CSS_PATH in base) "update" else "create", ATELIER_CSS_PATH, atelierCss(aesthetic)))
                if (html != app.htmlCode) add(CodeFileOperation("update", CodeProjectFiles.ENTRY, html))
            }
            val proposal = CodeProposal(CodeProjectFiles.snapshotHash(base), app.title, "Kit Atelier: ${aesthetic.name}", listOf("Actualizar tokens CSS y componentes reutilizables sin regenerar lógica."), ops)
            CodeProposal.apply(base, proposal, ops.map { it.path }.toSet())
            persistApp(app.copy(pendingProposal = proposal.encode(), updatedAtMillis = System.currentTimeMillis(),
                agentHistory = app.agentHistory + CodeAgentTurn("assistant", proposal.summary)), app)
            _uiState.update { it.copy(workspaceTab = 3) }
        }
    }

    fun fixConsoleErrors(activeAesthetic: AestheticPackage) {
        val errors = _uiState.value.consoleErrors
        if (errors.isEmpty()) return
        val fixPrompt = "Corrige estos errores detectados en la consola de ejecución JavaScript manteniendo intacta la interfaz y funcionalidad:\n" +
            errors.joinToString("\n") { "- $it" }
        iterateOnActiveApp(fixPrompt, activeAesthetic)
    }

    private fun launchMutation(block: suspend () -> Unit) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        _uiState.update { it.copy(isCommitting = true) }
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "No se pudo guardar el cambio: ${e.localizedMessage.orEmpty()}") }
            } finally { _uiState.update { it.copy(isCommitting = false) } }
        }
    }

    fun updateManualCode(newHtmlCode: String) = saveProjectFile(CodeProjectFiles.ENTRY, newHtmlCode)

    fun saveProjectFile(path: String, content: String) { mutateProjectFiles("Edición manual de $path") { files ->
        CodeProjectFiles.validatePath(path)
        require(path in files) { "El archivo ya no existe." }
        files + (path to content)
    } }

    fun createProjectFile(path: String) { mutateProjectFiles("Crear $path") { files ->
        CodeProjectFiles.validatePath(path)
        require(path !in files && !CodeProjectFiles.isBinary(path)) { "Importa las imágenes desde el selector de archivos." }
        files + (path to if (path.endsWith(".json")) "{}" else "")
    } }

    fun importProjectAsset(path: String, bytes: ByteArray) { mutateProjectFiles("Importar $path") { files ->
        CodeProjectFiles.validatePath(path)
        require(path !in files) { "Ese nombre ya existe." }
        files + (path to CodeProjectFiles.assetContent(path, bytes))
    } }

    fun renameProjectFile(from: String, to: String) { mutateProjectFiles("Renombrar $from a $to") { files ->
        CodeProjectFiles.validatePath(to)
        require(from != CodeProjectFiles.ENTRY && from in files && to !in files && CodeProjectFiles.isBinary(from) == CodeProjectFiles.isBinary(to)) { "No se puede renombrar ese archivo." }
        (files - from) + (to to files.getValue(from))
    } }

    fun deleteProjectFile(path: String) { mutateProjectFiles("Eliminar $path") { files ->
        require(path != CodeProjectFiles.ENTRY && path in files) { "No se puede eliminar ese archivo." }
        files - path
    } }

    private fun mutateProjectFiles(summary: String, transform: (Map<String,String>) -> Map<String,String>) {
        val app = activeProject() ?: return
        launchMutation {
            require(app.pendingProposal == null) { "Resuelve primero la propuesta pendiente del agente." }
            val result = transform(app.projectFiles())
            CodeProjectFiles.validate(result)
            if (result == app.projectFiles()) return@launchMutation
            val html = result.getValue(CodeProjectFiles.ENTRY)
            val extras = result - CodeProjectFiles.ENTRY
            val next = (app.versions.maxOfOrNull { it.versionNumber } ?: 0) + 1
            val now = System.currentTimeMillis()
            val revision = OrbitCodeAppVersion(next, summary, summary, html, now, files = extras)
            persistApp(app.copy(htmlCode = html, files = extras, updatedAtMillis = now, versions = app.versions + revision), app)
            _uiState.update { it.copy(consoleErrors = emptyList(), previewReloadNonce = it.previewReloadNonce + 1, statusMessage = "v$next · $summary") }
        }
    }

    fun restoreVersion(version: OrbitCodeAppVersion) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        val appId = _uiState.value.selectedAppId ?: return
        val currentApp = savedApps.value.firstOrNull { it.id == appId } ?: return
        launchMutation {
            require(currentApp.pendingProposal == null) { "Resuelve primero la propuesta pendiente." }
            val now = System.currentTimeMillis()
            persistApp(
                currentApp.copy(
                    htmlCode = version.htmlCode,
                    files = version.files,
                    updatedAtMillis = now,
                    versions = currentApp.versions + OrbitCodeAppVersion(
                        versionNumber = (currentApp.versions.maxOfOrNull { it.versionNumber } ?: 0) + 1,
                        prompt = "Restauración de v${version.versionNumber}",
                        summary = "Versión restaurada",
                        htmlCode = version.htmlCode,
                        timestampMillis = now,
                        files = version.files
                    )
                ), currentApp
            )
            _uiState.update {
                it.copy(
                    workspaceTab = 0,
                    consoleErrors = emptyList(),
                    previewReloadNonce = it.previewReloadNonce + 1,
                    statusMessage = "Versión v${version.versionNumber} restaurada en la vista previa."
                )
            }
        }
    }

    fun renameActiveApp(newTitle: String) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        val appId = _uiState.value.selectedAppId ?: return
        val currentApp = savedApps.value.firstOrNull { it.id == appId } ?: return
        val clean = newTitle.trim().take(48)
        if (clean.isBlank()) return
        launchMutation {
            persistApp(
                currentApp.copy(title = clean, updatedAtMillis = System.currentTimeMillis()), currentApp
            )
            _uiState.update { it.copy(statusMessage = "Nombre actualizado a \"$clean\".") }
        }
    }

    fun duplicateApp(app: OrbitCodeApp) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        launchMutation {
            val now = System.currentTimeMillis()
            val copyApp = app.copy(
                id = "app_" + java.util.UUID.randomUUID().toString(),
                title = app.title.take(40) + " (Copia)",
                pendingProposal = null,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            persistApp(copyApp)
            val from = settingsKey(app.id)
            val to = settingsKey(copyApp.id)
            prefs.edit().putString(to + "model", prefs.getString(from + "model", app.modelId))
                .putFloat(to + "temperature", prefs.getFloat(from + "temperature", 0.25f))
                .putInt(to + "maxTokens", prefs.getInt(from + "maxTokens", 8192))
                .putBoolean(to + "inherit", prefs.getBoolean(from + "inherit", true)).apply()
            _uiState.update { it.copy(statusMessage = "Duplicada en Mis Apps: \"${copyApp.title}\".") }
        }
    }

    fun deleteApp(appId: String) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        launchMutation {
            removeApp(appId)
            _uiState.update { state ->
                state.copy(
                    selectedAppId = if (state.selectedAppId == appId) null else state.selectedAppId,
                    statusMessage = "App eliminada de Mis Apps."
                )
            }
        }
    }

    fun importHtmlApp(fileName: String, htmlCode: String, fromGitHub: Boolean = false) {
        if (_uiState.value.isGenerating || _uiState.value.isCommitting) return
        val cleanHtml = if (fromGitHub) htmlCode.trim() else htmlCode
        if (cleanHtml.isBlank()) {
            _uiState.update { it.copy(errorMessage = "El archivo seleccionado está vacío.") }
            return
        }
        launchMutation {
            val now = System.currentTimeMillis()
            val title = fileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                .ifBlank { "App importada" }
                .take(48)
            val newId = "app_" + java.util.UUID.randomUUID().toString()
            val imported = OrbitCodeApp(
                id = newId,
                title = title,
                description = if (fromGitHub) "Importada desde GitHub" else "Importada desde archivo HTML",
                htmlCode = cleanHtml,
                modelId = if (fromGitHub) "" else _uiState.value.selectedModel.id,
                modelName = "Importada",
                aestheticName = if (fromGitHub) "Archivo de GitHub" else "Archivo local",
                createdAtMillis = now,
                updatedAtMillis = now,
                versions = listOf(
                    OrbitCodeAppVersion(
                        versionNumber = 1,
                        prompt = "Importación HTML",
                        summary = "Archivo cargado en Mis Apps",
                        htmlCode = cleanHtml,
                        timestampMillis = now
                    )
                )
            )
            persistApp(imported)
            _uiState.update {
                it.copy(
                    selectedAppId = newId,
                    contextFiles = null,
                    includeAgentHistory = true,
                    workspaceTab = if (fromGitHub) 1 else 0,
                    previewReloadNonce = it.previewReloadNonce + 1,
                    statusMessage = "\"$title\" importada y abierta."
                )
            }
        }
    }

    internal fun importProject(snapshot: CodeArchiveSnapshot, description: String) {
        launchMutation {
            val files=snapshot.files
            CodeProjectFiles.validate(files)
            require(isCompleteCodeStudioHtml(files.getValue(CodeProjectFiles.ENTRY))) { "index.html incompleto." }
            val now=System.currentTimeMillis()
            val id="app_"+java.util.UUID.randomUUID().toString()
            val html=files.getValue(CodeProjectFiles.ENTRY)
            val extras=files-CodeProjectFiles.ENTRY
            val model=_uiState.value.selectedModel
            val imported=OrbitCodeApp(id,snapshot.title.take(48).ifBlank { "Proyecto importado" },description,html,model.id,"Importado","Archivo local",
                now,now,listOf(OrbitCodeAppVersion(1,"Importación",description,html,now,files=extras)),files=extras)
            persistApp(imported)
            _uiState.update { it.copy(selectedAppId=id,contextFiles=null,includeAgentHistory=true,workspaceTab=0,
                previewReloadNonce=it.previewReloadNonce+1,statusMessage="Proyecto importado · ${files.size} archivos.") }
        }
    }

    private suspend fun resolveWorkflowModel(id: String): AiModelDescriptor {
        val model = catalogModels.value.firstOrNull { it.id == id } ?: container.openRouterClient.resolveTextModel(id)
        require(model.provider in setOf("firebase_ai","openrouter")) { "Proveedor de modelo no admitido." }
        if (model.provider == "openrouter") require(SecretsConfig.isOpenRouterConfigured) { "Configura OpenRouter en Llaves." }
        return model
    }

    internal fun startProRun(instruction: String, models: List<String>, limits: List<Int>, budget: Long) {
        val app=activeProject() ?: return
        val state=_uiState.value
        if(state.isGenerating || state.isCommitting || app.pendingProposal!=null || instruction.isBlank()) return
        if(models.size!=3 || limits.size!=3 || models.any { it.isBlank() } || limits.any { it !in 256..32768 } || budget !in 1500..250000) {
            _uiState.update { it.copy(errorMessage="Revisa modelos, límites y presupuesto.") }
            return
        }
        val files=app.projectFiles()
        val selected=(state.contextFiles ?: files.keys).intersect(files.keys).filterNot { CodeProjectFiles.isBinary(it) }.toSet()
        val run=CodeWorkflowRun(baseHash=CodeProjectFiles.snapshotHash(files),instruction=instruction,projectInstructions=app.agentInstructions,
            contextPaths=selected,steps=CODE_ROLES.mapIndexed { index,role -> CodeWorkflowStep(role,models[index],limits[index]) },
            budget=budget,temperature=state.temperature)
        executeProRun(app,run)
    }

    internal fun retryProRun() {
        val app=activeProject() ?: return
        val run=_proRun.value ?: return
        if(run.status !in setOf("failed","cancelled","interrupted","queued") || app.pendingProposal!=null) return
        executeProRun(app,run)
    }

    private fun executeProRun(app: OrbitCodeApp,run: CodeWorkflowRun) {
        val state=_uiState.value
        if(state.isGenerating || state.isCommitting) return
        _uiState.update { it.copy(isGenerating=true,workspaceTab=5,generationStage="Equipo Pro · preparando ejecución",streamingRawOutput="",errorMessage=null,statusMessage=null) }
        generationJob=viewModelScope.launch {
            try {
                val scope=previewScope(app.id)
                val result=workflow.run(run,app.projectFiles(),::resolveWorkflowModel,{ updated ->
                    runStore.save(scope,updated)
                    _proRun.value=updated
                    _uiState.update { it.copy(generationStage="Equipo Pro · " + (updated.steps.firstOrNull { step -> step.status=="running" }?.role ?: updated.status)) }
                },{ partial -> _uiState.update { it.copy(streamingRawOutput=partial.takeLast(4000)) } },app.title)
                _proRun.value=result
                _uiState.update { it.copy(statusMessage=if(result.status=="ready") "Equipo Pro terminó. Revisa la propuesta antes de aplicarla." else null,
                    errorMessage=result.error) }
            } catch(e: CancellationException) { _uiState.update { it.copy(statusMessage="Ejecución Pro detenida; el proyecto no cambió.") }; throw e }
              catch(e: Exception) { _uiState.update { it.copy(errorMessage=e.localizedMessage ?: "No se pudo ejecutar el equipo Pro.") } }
            finally { _uiState.update { it.copy(isGenerating=false,isCommitting=false,generationStage=null,streamingRawOutput="") } }
        }
    }

    internal fun reviewProProposal() {
        val app=activeProject() ?: return
        val run=_proRun.value ?: return
        launchMutation {
            require(app.pendingProposal==null) { "Resuelve la propuesta anterior." }
            val proposal=workflow.approvedProposal(run,app.projectFiles(),app.title)
            persistApp(app.copy(pendingProposal=proposal.encode(),updatedAtMillis=System.currentTimeMillis(),
                agentHistory=app.agentHistory+CodeAgentTurn("user",run.instruction)+CodeAgentTurn("assistant",
                    "Equipo Pro: ${proposal.summary}\nRevisión: ${reviewResult(run.steps[2].output).notes}")),app)
            val handed=run.copy(status="handed_off",modified=System.currentTimeMillis())
            runStore.save(previewScope(app.id),handed)
            _proRun.value=handed
            _uiState.update { it.copy(workspaceTab=3,statusMessage="Revisa el diff y selecciona cambios. Aún no se modificó el código.") }
        }
    }

    private data class CodeGeneration(
        val text: String,
        val resolvedModelId: String?,
        val tokens: Long?,
        val tokensEstimated: Boolean,
        val costUsd: Double?,
        val elapsedMillis: Long
    )

    private suspend fun executeModelGeneration(
        model: AiModelDescriptor,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double,
        maxTokens: Int
    ): CodeGeneration {
        val result = executor.execute(OrbitModelRequest(model,
            com.example.core.g5.g5IntegrationPrompt(container.appContext, currentUserId, systemPrompt),
            userPrompt,temperature,maxTokens)) { partial ->
            _uiState.update { it.copy(streamingRawOutput = partial) }
        }
        return CodeGeneration(result.text,result.resolvedModelId,result.tokens,result.tokensEstimated,result.costUsd,result.elapsedMillis)
    }

    private suspend fun buildCodeStudioSystemPrompt(
        activeAesthetic: AestheticPackage,
        inheritAesthetic: Boolean
    ): String {
        val base = buildString {
            appendLine("Eres ORBIT Code Studio, un ingeniero senior frontend/producto que construye aplicaciones web móviles autocontenidas de nivel producción.")
            appendLine("Reglas técnicas ESTRICTAS:")
            appendLine("1. Devuelve únicamente un objeto JSON completo, con esta estructura exacta: {\"title\":\"Proyecto\",\"summary\":\"Resumen\",\"plan\":[\"Paso\"],\"operations\":[{\"action\":\"create\",\"path\":\"index.html\",\"content\":\"<!DOCTYPE html><html>...</html>\"}]}.") 
            appendLine("Acciones: create (archivo nuevo), update (archivo existente, contenido completo), delete (sin content). No devuelvas archivos que no cambian. Cada ruta debe ser relativa y única. Crea index.html completo con CSS, JS, JSON y SVG locales. No shell, npm, dependencias externas ni operaciones sobre imágenes binarias.")
            appendLine("2. PROHIBIDO depender de CDNs externos, librerías de internet, Google Fonts externos o imágenes remotas rotas: usa CSS puro, Canvas/SVG inline y JavaScript vanilla limpio para que funcione 100% offline dentro de WebView.")
            appendLine("3. Incluye `<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\">` y diseño mobile-first cómodo con botones táctiles amplios (>=44px).")
            appendLine("4. Usa `localStorage` con `try/catch` cuando la app necesite guardar datos entre recargas.")
            appendLine("5. Evita errores de sintaxis JS, variables sin declarar o `alert()`/`confirm()` nativos (usa modales o toasts propios en HTML).")
            if (inheritAesthetic) {
                val c = activeAesthetic.colors
                appendLine()
                appendLine("DIRECCIÓN VISUAL HEREDADA DE ORBIT (${activeAesthetic.name} · ${activeAesthetic.era}):")
                appendLine("- Fondo principal: ${c.backgroundHex} · Secundario: ${c.backgroundSecondaryHex}")
                appendLine("- Tarjetas/superficies: ${c.surfaceHex} / elevada ${c.surfaceElevatedHex}")
                appendLine("- Primario: ${c.primaryHex} (texto sobre primario: ${c.onPrimaryHex}) · Secundario: ${c.secondaryHex} · Terciario: ${c.tertiaryHex}")
                appendLine("- Texto principal: ${c.textPrimaryHex} · Secundario: ${c.textSecondaryHex} · Borde: ${c.borderHex}")
                appendLine("- Material y geometría: ${activeAesthetic.surfaceTreatment.label}, radio tarjetas ${activeAesthetic.shapes.cardCornerDp}px, sombra sólida ${activeAesthetic.shapes.hardShadowOffsetDp}px.")
                appendLine("- Puedes usar orbit/atelier.css y sus variables --orbit-background, --orbit-primary, --orbit-on-primary, --orbit-text, --orbit-surface, --orbit-radius; clases orbit-card, orbit-button, orbit-input, orbit-surface. En nuevos proyectos se añadirá la hoja oficial al guardado.")
                appendLine("- Filosofía estética: ${activeAesthetic.subtitle}. Aplica esta identidad en serio en botones, tarjetas, fondos, brillos, bordes y animaciones CSS.")
            }
        }
        return base
    }

    companion object {
        fun provideFactory(
            container: OrbitContainer,
            userId: String? = null
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CodeStudioViewModel(container, userId) }
            }
    }
}

