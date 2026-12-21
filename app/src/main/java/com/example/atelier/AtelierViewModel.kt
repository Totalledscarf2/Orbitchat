package com.example.atelier

import android.graphics.Bitmap
import android.net.Uri
import com.example.core.network.AiModelDescriptor
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.firebase.AtelierAestheticDoc
import com.example.core.firebase.OrbitUserProfile
import com.example.core.network.SecretsConfig
import com.example.core.network.TavilySearchMode
import com.example.core.network.TavilySource
import com.google.firebase.ai.type.Schema
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class AestheticResearchDossier(
    val topic: String,
    val era: String,
    val documentedOrigins: String,
    val visualCharacteristics: String,
    val designPhilosophy: String,
    val materials: List<String>,
    val variations: List<String>,
    val aiCreativeInterpretation: String,
    val sources: List<TavilySource>
)

data class AtelierUiState(
    val previewPackage: AestheticPackage? = null,
    val selectedDetailPackage: AestheticPackage? = null,
    val editingPackage: AestheticPackage = AestheticCatalog.frutigerAero,
    val undoStack: List<AestheticPackage> = emptyList(),
    val isResearching: Boolean = false,
    val researchDossier: AestheticResearchDossier? = null,
    val isSynthesizing: Boolean = false,
    val conceptArtworkBitmap: Bitmap? = null,
    val referenceImages: List<Bitmap> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
}

class AtelierViewModel(
    private val container: OrbitContainer,
    private val currentUserId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(AtelierUiState())
    val uiState: StateFlow<AtelierUiState> = _uiState.asStateFlow()

    private val _collection = MutableStateFlow(AtelierCollection())
    val collection = _collection.asStateFlow()
    private val _gallery = MutableStateFlow<List<com.example.core.firebase.AtelierGalleryEntry>>(emptyList())
    val gallery = _gallery.asStateFlow()
    private val _empireBusy = MutableStateFlow(false)
    val empireBusy = _empireBusy.asStateFlow()
    private val _agentReport = MutableStateFlow<AtelierAgentReport?>(null)
    val agentReport = _agentReport.asStateFlow()

    private fun empireOperation(block: suspend () -> Unit) {
        if (_empireBusy.value) return
        _empireBusy.value = true
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "No se completó la operación. Revisa la conexión y la configuración.") }
            } finally { _empireBusy.value = false }
        }
    }

    fun refreshGallery() = empireOperation {
        _gallery.value = container.firestoreRepo.fetchAtelierGallery().getOrThrow()
    }

    fun submitGallery(pkg: AestheticPackage) = empireOperation {
        require(validateAestheticPackage(pkg).valid)
        container.firestoreRepo.submitAtelierGallery(
            java.util.UUID.randomUUID().toString(), AtelierPortable.encode(pkg)
        ).getOrThrow()
        _uiState.update { it.copy(statusMessage = "Publicación enviada a moderación.") }
    }

    fun rateGallery(id: String, stars: Int) = empireOperation {
        container.firestoreRepo.rateAtelierGallery(id, stars).getOrThrow()
        _uiState.update { it.copy(statusMessage = "Valoración guardada.") }
    }

    fun importEmpirePackage(raw: String) = empireOperation {
        val pkg = requireNotNull(AtelierPortable.decode(raw))
        container.atelierStore.upsertPackage(pkg)
        _uiState.update { it.copy(statusMessage = "Importada en Mi Atelier: ${pkg.name}") }
    }

    fun installGalleryEntry(raw: String) = importEmpirePackage(raw)

    fun updateCollection(id: String, group: String? = null, toggleFavorite: Boolean = false) = empireOperation {
        val old = _collection.value
        val favorites = if (!toggleFavorite) old.favorites else if (id in old.favorites)
            old.favorites - id else old.favorites + id
        val groups = if (group == null) old.groups else if (group.isBlank()) old.groups - id
            else old.groups + (id to group.trim().take(60))
        val next = AtelierCollection(favorites, groups)
        container.atelierStore.saveAtelierCollection(currentUserId, next)
        _collection.value = next
    }

    fun runCreativeCollective(brief: String, modelId: String) = empireOperation {
        require(brief.isNotBlank())
        val system = com.example.core.g5.g5IntegrationPrompt(container.appContext, currentUserId,
            "Eres parte del equipo creativo de Atelier. Responde en español con instrucciones concretas de diseño.")
        suspend fun ask(prompt: String): String {
            if (modelId.isBlank()) return container.geminiAi.generateTextUnary(prompt, system).take(5000)
            val model = container.openRouterClient.resolveTextModel(modelId)
            return container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                model = model, history = emptyList(), userPrompt = prompt,
                attachedBitmaps = emptyList(), temperature = 0.6, maxTokens = 2048,
                allowAutonomousTavilyTool = false, canAffordSearchTokens = { false },
                onToolStatus = {}, systemPrompt = system
            ).content.take(5000)
        }
        val direction = ask("Director de arte. Define la dirección para este brief: ${brief.take(4000)}")
        val design = ask("Diseñador. Propón paleta, tipografía, materiales y movimiento. Brief: ${brief.take(4000)}\nDirección: $direction")
        val audit = ask("Auditor. Revisa contraste, legibilidad y coherencia. Señala riesgos y mejoras. Propuesta: $design")
        _agentReport.value = AtelierAgentReport(direction, design, audit)
    }

    fun useAgentReport() {
        val report = _agentReport.value ?: return
        updateCreative { it.copy(brief = (report.direction + "\n" + report.design + "\n" + report.audit).take(4000)) }
    }

    private val _creativeDraft = MutableStateFlow<AtelierCreativeDraft?>(null)
    val creativeDraft = _creativeDraft.asStateFlow()
    private val _creativeBusy = MutableStateFlow(false)
    val creativeBusy = _creativeBusy.asStateFlow()
    private val _creativeModels = MutableStateFlow<List<AiModelDescriptor>>(emptyList())
    val creativeModels = _creativeModels.asStateFlow()

    init {
        viewModelScope.launch {
            _collection.value = container.atelierStore.loadAtelierCollection(currentUserId)
            try {
                _creativeDraft.value = container.atelierStore.loadCreativeDraft(currentUserId) ?: AtelierCreativeDraft()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _creativeDraft.value = AtelierCreativeDraft()
                _uiState.update { it.copy(errorMessage = "No se pudo recuperar el borrador de Canvas.") }
            }
            _creativeDraft.filterNotNull().collect { draft ->
                try {
                    container.atelierStore.saveCreativeDraft(currentUserId, draft)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(errorMessage = "No se pudo autoguardar Canvas. Comprueba el almacenamiento.") }
                }
            }
        }
    }

    fun updateCreative(transform: (AtelierCreativeDraft) -> AtelierCreativeDraft) {
        if (_creativeBusy.value || _uiState.value.isSynthesizing) return
        _creativeDraft.update { draft -> draft?.let(transform) }
        _creativeDraft.value?.packageDraft?.let { pkg ->
            if (_uiState.value.previewPackage?.id == pkg.id && validateAestheticPackage(pkg).valid) {
                _uiState.update { it.copy(previewPackage = enforceAestheticCoherence(pkg)) }
            }
        }
    }

    fun editCreative(transform: (AestheticPackage) -> AestheticPackage) =
        updateCreative { it.edit(transform(it.packageDraft)) }

    fun resetCreative() {
        if (_creativeBusy.value || _uiState.value.isSynthesizing) return
        val previous = _creativeDraft.value ?: return
        if (_uiState.value.previewPackage?.id == previous.packageDraft.id) exitPreview()
        _creativeDraft.value = AtelierCreativeDraft()
        viewModelScope.launch { previous.references.forEach { container.atelierStore.deleteCreativeReference(it) } }
    }

    fun importCreativeReferences(uris: List<Uri>) {
        if (_creativeBusy.value || _uiState.value.isSynthesizing) return
        val draft = _creativeDraft.value ?: return
        _creativeBusy.value = true
        viewModelScope.launch {
            try {
                val remaining = AtelierCreativeDraft.REFERENCE_LIMIT - draft.references.size
                val picked = uris.take(remaining.coerceAtLeast(0))
                val imported = picked.mapNotNull { container.atelierStore.importCreativeReference(it) }
                _creativeDraft.update { it?.copy(references = draft.references + imported) }
                if (imported.size < picked.size) _uiState.update { it.copy(errorMessage = "Algunas imágenes no se pudieron importar.") }
            } finally {
                _creativeBusy.value = false
            }
        }
    }

    fun removeCreativeReference(uri: String) {
        updateCreative { it.copy(references = it.references - uri) }
        if (_creativeDraft.value?.references?.contains(uri) == false) {
            viewModelScope.launch { container.atelierStore.deleteCreativeReference(uri) }
        }
    }

    fun refreshCreativeModels() {
        viewModelScope.launch {
            try {
                _creativeModels.value = container.openRouterClient.fetchLiveModels().filter {
                    it.modalityLabel.substringAfter("->", "").contains("text", true)
                }.sortedBy { it.name }
                _uiState.update { it.copy(statusMessage = "${_creativeModels.value.size} modelos de texto disponibles.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "No se pudo cargar el catálogo de OpenRouter.") }
            }
        }
    }

    fun materializeCreativeResearch(dossier: AestheticResearchDossier) {
        if (_creativeDraft.value == null || _creativeBusy.value || _uiState.value.isSynthesizing) {
            _uiState.update { it.copy(errorMessage = "Canvas no está listo; vuelve a intentarlo.") }
            return
        }
        updateCreative { it.copy(
            brief = "Materializa '${dossier.topic}': ${dossier.visualCharacteristics}. ${dossier.aiCreativeInterpretation}".take(4000),
            webResearch = dossier.sources.isEmpty() && SecretsConfig.isTavilyConfigured
        ) }
        generateCreative()
    }

    fun generateCreative() {
        val draft = _creativeDraft.value ?: return
        if (_creativeBusy.value || _uiState.value.isSynthesizing) return
        if (draft.brief.isBlank() && draft.references.isEmpty()) return
        synthesizeAestheticPackage(
            description = draft.brief,
            blendBaseAestheticA = null, blendBaseAestheticB = null,
            generateConceptArt = draft.conceptArt, useWebTavily = draft.webResearch,
            creative = draft
        )
    }

    fun previewCreative() {
        _creativeDraft.value?.packageDraft?.let(::startPreview)
    }

    fun saveCreative(installImmediately: Boolean, onApplied: (AestheticPackage) -> Unit = {}) {
        if (_creativeBusy.value || _uiState.value.isSynthesizing) return
        val draft = _creativeDraft.value ?: return
        val pkg = enforceAestheticCoherence(draft.packageDraft)
        val validation = validateAestheticPackage(pkg)
        if (!validation.valid) {
            _uiState.update { it.copy(errorMessage = validation.issues.joinToString("\n")) }
            return
        }
        _creativeBusy.value = true
        viewModelScope.launch {
            try {
                container.atelierStore.upsertPackage(pkg)
                if (installImmediately) container.atelierStore.setActiveAestheticId(pkg.id)
                // Commit the local creation and rotate to a fresh identity: Canvas cannot overwrite a saved aesthetic.
                container.atelierStore.saveCreativeDraft(currentUserId, AtelierCreativeDraft().also { _creativeDraft.value = it })
                if (_uiState.value.previewPackage?.id == pkg.id) exitPreview()
                if (installImmediately) onApplied(pkg)
                _uiState.update { it.copy(statusMessage = "${pkg.name} guardada en Mi Atelier.", errorMessage = null) }
                draft.references.forEach { container.atelierStore.deleteCreativeReference(it) }
                if (!currentUserId.isNullOrBlank()) {
                    val result = container.firestoreRepo.saveAestheticPackage(
                        aestheticId = pkg.id, name = pkg.name, subtitle = pkg.subtitle,
                        originSummary = pkg.originSummary, visualPhilosophy = pkg.visualPhilosophy,
                        sourceAttribution = pkg.sourceAttribution, packagePayloadJson = pkg.toJsonString(),
                        installed = installImmediately, published = false, favorite = false
                    )
                    if (result.isSuccess && installImmediately) container.firestoreRepo.updateActiveAesthetic(pkg.id)
                    if (result.isFailure) _uiState.update { it.copy(errorMessage = "Guardado local; sincronización en la nube pendiente.") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "No se completó el guardado. Revisa Mi Atelier antes de reintentar.") }
            } finally {
                _creativeBusy.value = false
            }
        }
    }

    private var lastUndoPushMs = 0L

    val profile: StateFlow<OrbitUserProfile?> = (
        if (currentUserId.isNullOrBlank()) flowOf(null)
        else container.firestoreRepo.observeUserProfile(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(null)
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val savedAestheticDocs: StateFlow<List<AtelierAestheticDoc>> = (
        if (currentUserId.isNullOrBlank()) flowOf(emptyList())
        else container.firestoreRepo.observeUserAesthetics(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val localSavedPackages: StateFlow<List<AestheticPackage>> = container.atelierStore.savedPackagesFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val localActiveAestheticId: StateFlow<String> = container.atelierStore.activeAestheticIdFlow
        .catch { emit("frutiger_aero") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "frutiger_aero")

    val savedPackages: StateFlow<List<AestheticPackage>> = combine(
        localSavedPackages,
        savedAestheticDocs
    ) { localList, cloudDocs ->
        val cloudList = cloudDocs.mapNotNull { doc ->
            AestheticPackage.fromJsonString(doc.packagePayloadJson, doc.id)
        }
        val merged = linkedMapOf<String, AestheticPackage>()
        localList.forEach { merged[it.id] = it }
        cloudList.forEach { merged.putIfAbsent(it.id, it) }
        merged.values.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeAesthetic: StateFlow<AestheticPackage> = combine(
        profile,
        savedPackages,
        _uiState,
        localActiveAestheticId
    ) { prof, customList, ui, localId ->
        ui.previewPackage ?: run {
            val activeId = prof?.activeAestheticId?.takeIf { it.isNotBlank() } ?: localId
            AestheticCatalog.findBuiltIn(activeId)
                ?: customList.firstOrNull { it.id == activeId }
                ?: AestheticCatalog.findBuiltIn(localId)
                ?: customList.firstOrNull { it.id == localId }
                ?: AestheticCatalog.frutigerAero
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AestheticCatalog.frutigerAero)

    private fun extractFirestore(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()

    fun openDetail(pkg: AestheticPackage) {
        _uiState.update { it.copy(selectedDetailPackage = pkg) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(selectedDetailPackage = null) }
    }

    fun startPreview(pkg: AestheticPackage) {
        val coherent = enforceAestheticCoherence(pkg)
        val check = validateAestheticPackage(coherent)
        if (!check.valid) {
            _uiState.update { it.copy(errorMessage = check.issues.joinToString("\n")) }
            return
        }
        _uiState.update {
            it.copy(
                previewPackage = coherent,
                statusMessage = "Vista previa activa: ${coherent.name}"
            )
        }
    }

    fun exitPreview() {
        _uiState.update { it.copy(previewPackage = null, statusMessage = null) }
    }

    fun loadIntoCustomizer(pkg: AestheticPackage) {
        _uiState.update { state ->
            val nextUndo = if (state.editingPackage != pkg) {
                (listOf(state.editingPackage) + state.undoStack).take(15)
            } else state.undoStack
            state.copy(editingPackage = pkg, previewPackage = pkg, undoStack = nextUndo)
        }
    }

    fun updateEditingPackage(transform: (AestheticPackage) -> AestheticPackage) {
        val now = System.currentTimeMillis()
        val shouldPushUndo = now - lastUndoPushMs > 900L
        if (shouldPushUndo) lastUndoPushMs = now

        _uiState.update { state ->
            val updated = transform(state.editingPackage)
            val nextUndo = if (shouldPushUndo && updated != state.editingPackage) {
                (listOf(state.editingPackage) + state.undoStack).take(15)
            } else {
                state.undoStack
            }
            state.copy(
                editingPackage = updated,
                previewPackage = updated,
                undoStack = nextUndo
            )
        }
    }

    fun undoLastChange() {
        _uiState.update { state ->
            val previous = state.undoStack.firstOrNull() ?: return@update state
            state.copy(
                editingPackage = previous,
                previewPackage = previous,
                undoStack = state.undoStack.drop(1),
                statusMessage = "Cambio deshecho: vuelto a '${previous.name}'."
            )
        }
    }

    fun installAesthetic(pkg: AestheticPackage, onApplied: (AestheticPackage) -> Unit = {}) {
        if (_creativeDraft.value?.packageDraft?.id == pkg.id) {
            saveCreative(true, onApplied)
            return
        }
        val coherent = enforceAestheticCoherence(pkg)
        val validation = validateAestheticPackage(coherent)
        if (!validation.valid) {
            _uiState.update { it.copy(errorMessage = validation.issues.joinToString("\n")) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, statusMessage = "Instalando ${coherent.name}...") }
            val readyPkg = attachPendingConceptArtIfNeeded(coherent)
            if (!readyPkg.isBuiltIn) {
                container.atelierStore.upsertPackage(readyPkg)
            }
            container.atelierStore.setActiveAestheticId(readyPkg.id)

            if (!currentUserId.isNullOrBlank()) {
                if (!readyPkg.isBuiltIn) {
                    container.firestoreRepo.saveAestheticPackage(
                        aestheticId = readyPkg.id,
                        name = readyPkg.name,
                        subtitle = readyPkg.subtitle,
                        originSummary = readyPkg.originSummary,
                        visualPhilosophy = readyPkg.visualPhilosophy,
                        sourceAttribution = readyPkg.sourceAttribution,
                        packagePayloadJson = readyPkg.toJsonString(),
                        installed = true,
                        published = true,
                        favorite = true
                    )
                }
                container.firestoreRepo.updateActiveAesthetic(readyPkg.id)
            }

            onApplied(readyPkg)
            _uiState.update {
                it.copy(
                    editingPackage = readyPkg,
                    previewPackage = null,
                    statusMessage = "${readyPkg.name} instalada en todo ORBIT."
                )
            }
        }
    }

    fun saveCustomAesthetic(
        pkg: AestheticPackage,
        installImmediately: Boolean,
        onApplied: (AestheticPackage) -> Unit = {}
    ) {
        val coherent = enforceAestheticCoherence(pkg)
        val validation = validateAestheticPackage(coherent)
        if (!validation.valid) {
            _uiState.update { it.copy(errorMessage = validation.issues.joinToString("\n")) }
            return
        }
        viewModelScope.launch {
            val cleanId = if (coherent.isBuiltIn || coherent.id.isBlank()) {
                "custom_${coherent.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(28)}_${System.currentTimeMillis() % 10000}"
            } else {
                coherent.id
            }
            val withArt = attachPendingConceptArtIfNeeded(coherent.copy(id = cleanId, isBuiltIn = false))
            container.atelierStore.upsertPackage(withArt)
            if (installImmediately) {
                container.atelierStore.setActiveAestheticId(cleanId)
            }

            if (!currentUserId.isNullOrBlank()) {
                val saveRes = container.firestoreRepo.saveAestheticPackage(
                    aestheticId = cleanId,
                    name = withArt.name,
                    subtitle = withArt.subtitle,
                    originSummary = withArt.originSummary,
                    visualPhilosophy = withArt.visualPhilosophy,
                    sourceAttribution = withArt.sourceAttribution,
                    packagePayloadJson = withArt.toJsonString(),
                    installed = installImmediately,
                    published = false,
                    favorite = false
                )
                if (saveRes.isSuccess && installImmediately) {
                    container.firestoreRepo.updateActiveAesthetic(cleanId)
                }
            }

            if (installImmediately) {
                onApplied(withArt)
            }
            _uiState.update {
                it.copy(
                    editingPackage = withArt,
                    previewPackage = if (installImmediately) null else it.previewPackage,
                    statusMessage = if (installImmediately) {
                        "Guardada e instalada en todo ORBIT: ${withArt.name}"
                    } else {
                        "Guardada en Mi Atelier: ${withArt.name}"
                    }
                )
            }
        }
    }

    private suspend fun attachPendingConceptArtIfNeeded(pkg: AestheticPackage): AestheticPackage {
        if (_uiState.value.editingPackage.id != pkg.id) return pkg
        val bmp = _uiState.value.conceptArtworkBitmap ?: return pkg
        if (pkg.customWallpaperUri.isNotBlank()) return pkg
        val targetId = pkg.id.ifBlank { "custom_${System.currentTimeMillis()}" }
        val savedUri = container.atelierStore.persistConceptArtwork(targetId, bmp)
        return if (!savedUri.isNullOrBlank()) {
            pkg.copy(customWallpaperUri = savedUri)
        } else {
            pkg
        }
    }

    fun deleteSavedAesthetic(id: String) {
        viewModelScope.launch {
            container.atelierStore.deletePackage(id)
            if (!currentUserId.isNullOrBlank()) {
                if (profile.value?.activeAestheticId == id) {
                    container.firestoreRepo.updateActiveAesthetic("frutiger_aero")
                }
                container.firestoreRepo.deleteAestheticPackage(id)
            }
            _uiState.update { it.copy(statusMessage = "Estética eliminada de Mi Atelier.") }
        }
    }

    fun addReferenceImage(bitmap: Bitmap) {
        _uiState.update { it.copy(referenceImages = (it.referenceImages + bitmap).take(3)) }
    }

    fun removeReferenceImage(index: Int) {
        _uiState.update { state ->
            state.copy(referenceImages = state.referenceImages.filterIndexed { i, _ -> i != index })
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private data class TavilyAestheticLookup(
        val sources: List<TavilySource>,
        val webContext: String,
        val fallbackNotice: String? = null
    )

    private suspend fun fetchTavilyAestheticContext(
        topic: String,
        mode: TavilySearchMode
    ): TavilyAestheticLookup {
        if (!SecretsConfig.isTavilyConfigured) {
            return TavilyAestheticLookup(
                sources = emptyList(),
                webContext = "",
                fallbackNotice = "Tavily no configurado en Llaves: generado solo con conocimiento del modelo."
            )
        }
        val uid = currentUserId?.takeIf { it.isNotBlank() }
        if (uid != null) {
            val remaining = profile.value?.searchTokensRemaining ?: 60L
            if (remaining < mode.maxCostTokens.toLong()) {
                return TavilyAestheticLookup(
                    sources = emptyList(),
                    webContext = "",
                    fallbackNotice = "Tokens Tavily insuficientes ($remaining disponibles): generado sin búsqueda web."
                )
            }
        }
        val query = "$topic aesthetic Aesthetics Wiki visual design color palette typography materials textures UI"
        val tavilyRes = container.tavilyClient.search(query, mode)
        if (uid != null) {
            runCatching {
                container.firestoreRepo.recordTavilySearchCharge(
                    query = "Atelier research: $topic",
                    mode = mode.firestoreMode,
                    tokensToDeduct = tavilyRes.actualTokensConsumed.toLong(),
                    resultCount = tavilyRes.sources.size.toLong(),
                    succeeded = true
                )
            }
        }
        val contextText = buildString {
            if (tavilyRes.answerSummary.isNotBlank()) {
                appendLine("Resumen Tavily:")
                appendLine(tavilyRes.answerSummary)
                appendLine()
            }
            tavilyRes.sources.take(7).forEach { s ->
                appendLine("Fuente: ${s.title} (${s.url})")
                val detail = s.extractedContent.ifBlank { s.snippet }
                if (detail.isNotBlank()) appendLine(detail.take(900))
                appendLine()
            }
        }.trim()
        return TavilyAestheticLookup(
            sources = tavilyRes.sources,
            webContext = contextText
        )
    }

    fun researchAesthetic(topic: String, useWebTavily: Boolean) {
        val clean = topic.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResearching = true,
                    errorMessage = null,
                    statusMessage = if (useWebTavily && SecretsConfig.isTavilyConfigured) {
                        "Buscando '$clean' en la web con Tavily..."
                    } else {
                        "Investigando '$clean' con IA..."
                    }
                )
            }
            try {
                val lookup = if (useWebTavily) {
                    runCatching { fetchTavilyAestheticContext(clean, TavilySearchMode.EXHAUSTIVO) }
                        .getOrElse { err ->
                            TavilyAestheticLookup(
                                emptyList(),
                                "",
                                "Tavily falló (${err.localizedMessage?.take(80) ?: "red"}); investigado con IA."
                            )
                        }
                } else {
                    TavilyAestheticLookup(emptyList(), "", null)
                }

                val schema = Schema.obj(
                    properties = mapOf(
                        "era" to Schema.string(),
                        "documentedOrigins" to Schema.string(),
                        "visualCharacteristics" to Schema.string(),
                        "designPhilosophy" to Schema.string(),
                        "materials" to Schema.array(Schema.string()),
                        "variations" to Schema.array(Schema.string()),
                        "aiCreativeInterpretation" to Schema.string()
                    )
                )
                val prompt = buildString {
                    appendLine("Investiga a profundidad la estética digital/visual: \"$clean\".")
                    if (lookup.webContext.isNotBlank()) {
                        appendLine("Fuentes reales recuperadas por Tavily (Aesthetics Wiki / web):")
                        appendLine(lookup.webContext)
                    }
                    if (_uiState.value.referenceImages.isNotEmpty()) {
                        appendLine("El usuario adjuntó imágenes de referencia visual; analiza su composición, materiales, colores, tipografía, iluminación y jerarquía.")
                    }
                    appendLine("Distingue claramente entre información histórica documentada ('documentedOrigins') e interpretación creativa para una app móvil ('aiCreativeInterpretation').")
                    appendLine("Devuelve un objeto JSON en español con exactamente las claves:")
                    appendLine("- \"era\" (string)")
                    appendLine("- \"documentedOrigins\" (string)")
                    appendLine("- \"visualCharacteristics\" (string con colores hex clave, tipografía y motivos gráficos)")
                    appendLine("- \"designPhilosophy\" (string)")
                    appendLine("- \"materials\" (array de strings)")
                    appendLine("- \"variations\" (array de strings)")
                    appendLine("- \"aiCreativeInterpretation\" (string)")
                }

                val jsonStr = container.geminiAi.generateStructuredJson(
                    prompt = prompt,
                    schema = schema,
                    attachedBitmaps = _uiState.value.referenceImages
                )
                val obj = JSONObject(jsonStr)
                fun JSONArray?.toList(): List<String> =
                    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }

                val dossier = AestheticResearchDossier(
                    topic = clean,
                    era = obj.optString("era", "Contemporáneo"),
                    documentedOrigins = obj.optString("documentedOrigins", ""),
                    visualCharacteristics = obj.optString("visualCharacteristics", ""),
                    designPhilosophy = obj.optString("designPhilosophy", ""),
                    materials = obj.optJSONArray("materials").toList(),
                    variations = obj.optJSONArray("variations").toList(),
                    aiCreativeInterpretation = obj.optString("aiCreativeInterpretation", ""),
                    sources = lookup.sources
                )
                _uiState.update {
                    it.copy(
                        isResearching = false,
                        researchDossier = dossier,
                        statusMessage = lookup.fallbackNotice ?: if (lookup.sources.isNotEmpty()) {
                            "Dossier de '$clean' listo (${lookup.sources.size} fuentes Tavily)."
                        } else {
                            "Dossier de '$clean' listo."
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AtelierVM", "Research failed, building local dossier", e)
                val fallbackPkg = buildDeterministicFallbackPackage(clean, null, null)
                val localDossier = AestheticResearchDossier(
                    topic = clean,
                    era = fallbackPkg.era,
                    documentedOrigins = "Referencia rápida generada localmente para '$clean'. ${fallbackPkg.originSummary}",
                    visualCharacteristics = "Paleta principal ${fallbackPkg.colors.primaryHex}, tratamiento ${fallbackPkg.surfaceTreatment.label} y tipografía ${fallbackPkg.typography.displayFont.label}.",
                    designPhilosophy = fallbackPkg.visualPhilosophy,
                    materials = fallbackPkg.materials,
                    variations = listOf("$clean Luminoso", "$clean Oscuro / Neón"),
                    aiCreativeInterpretation = "Propuesta lista para materializar en el Estudio 10D y ajustar en vivo.",
                    sources = emptyList()
                )
                _uiState.update {
                    it.copy(
                        isResearching = false,
                        researchDossier = localDossier,
                        errorMessage = e.localizedMessage ?: "No se pudo consultar la IA en la nube; se generó un dossier local."
                    )
                }
            }
        }
    }

    fun applyCoherenceToEditing() {
        updateEditingPackage { enforceAestheticCoherence(it) }
        _uiState.update { it.copy(statusMessage = "Coherencia estética y contraste WCAG aplicados.") }
    }

    fun synthesizeAestheticPackage(
        description: String,
        blendBaseAestheticA: AestheticPackage?,
        blendBaseAestheticB: AestheticPackage?,
        generateConceptArt: Boolean,
        enforceCoherence: Boolean = true,
        useWebTavily: Boolean = SecretsConfig.isTavilyConfigured,
        creative: AtelierCreativeDraft? = null
    ) {
        if (_uiState.value.isSynthesizing || _creativeBusy.value) return
        val clean = description.trim()
        if (clean.isBlank() && (creative?.references?.isEmpty() ?: _uiState.value.referenceImages.isEmpty())) return
        _uiState.update { it.copy(isSynthesizing = true) }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizing = true,
                    errorMessage = null,
                    statusMessage = if (useWebTavily && SecretsConfig.isTavilyConfigured && clean.isNotBlank()) {
                        "Investigando '$clean' en Tavily Web antes de sintetizar..."
                    } else {
                        "Sintetizando transformación estética en 10 dimensiones..."
                    },
                    conceptArtworkBitmap = if (creative == null) null else it.conceptArtworkBitmap
                )
            }
            var loadedReferences: List<Bitmap> = emptyList()
            try {
            val references = if (creative != null) {
                container.atelierStore.readCreativeReferences(creative.references).also { loadedReferences = it }
            } else _uiState.value.referenceImages
            require(clean.isNotBlank() || references.isNotEmpty()) { "No se pudieron leer las referencias." }
            val newId = creative?.packageDraft?.id ?: "custom_${System.currentTimeMillis()}"
            var usedLocalFallback = false
            var synthesisErrorMsg: String? = null
            var usedSources: List<TavilySource> = emptyList()
            var tavilyWebContext = ""
            var tavilyNotice: String? = null

            if (useWebTavily && clean.isNotBlank() && SecretsConfig.isTavilyConfigured) {
                val existingDossier = _uiState.value.researchDossier
                if (existingDossier != null &&
                    existingDossier.sources.isNotEmpty() &&
                    (existingDossier.topic.equals(clean, ignoreCase = true) || clean.contains(existingDossier.topic, ignoreCase = true))
                ) {
                    usedSources = existingDossier.sources
                    tavilyWebContext = existingDossier.sources.take(5).joinToString("\n\n") { s ->
                        "Fuente: ${s.title} (${s.url})\n${s.extractedContent.ifBlank { s.snippet }.take(700)}"
                    }
                } else {
                    val lookup = runCatching { fetchTavilyAestheticContext(clean, when (creative?.researchCredits ?: 1) {
                        3 -> TavilySearchMode.EXHAUSTIVO
                        12 -> TavilySearchMode.INVESTIGACION
                        else -> TavilySearchMode.BUSCA
                    }) }
                        .getOrElse { err ->
                            TavilyAestheticLookup(
                                emptyList(),
                                "",
                                "Tavily no pudo consultar la web (${err.localizedMessage?.take(70) ?: "red"})."
                            )
                        }
                    usedSources = lookup.sources
                    tavilyWebContext = lookup.webContext
                    tavilyNotice = lookup.fallbackNotice
                    if (usedSources.isNotEmpty()) {
                        val quickDossier = AestheticResearchDossier(
                            topic = clean.take(80),
                            era = "Investigación Tavily",
                            documentedOrigins = usedSources.firstOrNull()?.snippet.orEmpty(),
                            visualCharacteristics = tavilyWebContext.take(600),
                            designPhilosophy = "Fuentes web en vivo consultadas automáticamente al generar.",
                            materials = emptyList(),
                            variations = emptyList(),
                            aiCreativeInterpretation = "",
                            sources = usedSources
                        )
                        _uiState.update { it.copy(researchDossier = quickDossier) }
                    }
                }
            }

            _uiState.update {
                it.copy(statusMessage = "Sintetizando transformación estética en 10 dimensiones...")
            }

            val rawPkg: AestheticPackage = try {
                val schema = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "subtitle" to Schema.string(),
                        "era" to Schema.string(),
                        "originSummary" to Schema.string(),
                        "visualPhilosophy" to Schema.string(),
                        "materials" to Schema.array(Schema.string()),
                        "principles" to Schema.array(Schema.string()),
                        "backgroundHex" to Schema.string(),
                        "backgroundSecondaryHex" to Schema.string(),
                        "surfaceHex" to Schema.string(),
                        "surfaceElevatedHex" to Schema.string(),
                        "surfaceAlpha" to Schema.double(),
                        "primaryHex" to Schema.string(),
                        "onPrimaryHex" to Schema.string(),
                        "secondaryHex" to Schema.string(),
                        "tertiaryHex" to Schema.string(),
                        "textPrimaryHex" to Schema.string(),
                        "textSecondaryHex" to Schema.string(),
                        "borderHex" to Schema.string(),
                        "glowHex" to Schema.string(),
                        "isDark" to Schema.boolean(),
                        "displayFont" to Schema.enumeration(OrbitFontChoice.entries.map { it.name }),
                        "bodyFont" to Schema.enumeration(OrbitFontChoice.entries.map { it.name }),
                        "monoFont" to Schema.enumeration(OrbitFontChoice.entries.map { it.name }),
                        "uppercaseHeaders" to Schema.boolean(),
                        "displayWeight" to Schema.integer(),
                        "fontScale" to Schema.double(),
                        "displayScaleMultiplier" to Schema.double(),
                        "displayLetterSpacingSp" to Schema.double(),
                        "cardCornerDp" to Schema.integer(),
                        "cutCorners" to Schema.boolean(),
                        "hardShadowOffsetDp" to Schema.integer(),
                        "borderWidthDp" to Schema.double(),
                        "frameStyle" to Schema.enumeration(AestheticFrameStyle.entries.map { it.name }),
                        "surfaceTreatment" to Schema.enumeration(SurfaceTreatment.entries.map { it.name }),
                        "surfaceTexture" to Schema.enumeration(SurfaceTextureOverlay.entries.map { it.name }),
                        "textureIntensity" to Schema.double(),
                        "patternIntensity" to Schema.double(),
                        "gradientAngleDeg" to Schema.double(),
                        "gradientIntensity" to Schema.double(),
                        "glowIntensity" to Schema.double(),
                        "specularHighlightStrength" to Schema.double(),
                        "vignetteStrength" to Schema.double(),
                        "iconStyleName" to Schema.enumeration(listOf("OUTLINED", "FILLED", "ROUNDED", "SHARP")),
                        "ornamentStyle" to Schema.enumeration(AestheticOrnamentStyle.entries.map { it.name }),
                        "motionStyle" to Schema.enumeration(MotionStyle.entries.map { it.name }),
                        "speedMultiplier" to Schema.double(),
                        "pressBounceScale" to Schema.double(),
                        "densityMultiplier" to Schema.double(),
                        "screenPaddingDp" to Schema.integer(),
                        "itemGapDp" to Schema.integer(),
                        "homeLayout" to Schema.enumeration(HomeLayoutStyle.entries.map { it.name }),
                        "navChrome" to Schema.enumeration(NavChromeStyle.entries.map { it.name }),
                        "navPositionName" to Schema.enumeration(listOf("LEFT", "RIGHT", "TOP", "BOTTOM")),
                        "navWidthDp" to Schema.integer(),
                        "navShowLabels" to Schema.boolean(),
                        "searchBarStyleName" to Schema.enumeration(listOf("FROSTED_PILL", "OUTLINED_BOX", "MINIMAL_LINE", "SOLID_CARD")),
                        "logoPositionName" to Schema.enumeration(listOf("CENTER", "LEFT", "RIGHT")),
                        "pillarColumns" to Schema.integer(),
                        "backgroundPattern" to Schema.enumeration(BackgroundPattern.entries.map { it.name }),
                        "workflowSaverMotif" to Schema.enumeration(WorkflowSaverMotif.entries.map { it.name }),
                        "workflowSaverPace" to Schema.double(),
                        "workflowSaverDensity" to Schema.integer(),
                        "intelligenceChatLayout" to Schema.enumeration(listOf("BUBBLES", "TERMINAL", "EDITORIAL")),
                        "musicPlayerLayout" to Schema.enumeration(listOf("COSMIC_CARD", "VINYL_ORBIT", "STUDIO_DECK", "MINIMAL_BAR")),
                        "musicControlStyle" to Schema.enumeration(listOf("FILLED_CIRCLE", "GLASS_PILL", "OUTLINE_SHARP")),
                        "singulusGalleryLayout" to Schema.enumeration(listOf("LIST", "GRID", "SPOTLIGHT")),
                        "atelierCatalogLayout" to Schema.enumeration(listOf("CARDS", "COMPACT_GRID", "MAGAZINE")),
                        "intelAccentHex" to Schema.string(),
                        "atelierAccentHex" to Schema.string(),
                        "musicAccentHex" to Schema.string(),
                        "singulusAccentHex" to Schema.string()
                    )
                )

                val prompt = buildString {
                    appendLine(if (creative != null) "Crea una estética original desde cero en 10 dimensiones para la app móvil ORBIT, sin fusionar ni refinar estéticas existentes." else "Diseña una transformación estética integral y fiel en 10 dimensiones para la app móvil ORBIT.")
                    if (clean.isNotBlank()) appendLine("Instrucción del usuario: \"$clean\"")
                    if (blendBaseAestheticA != null) {
                        appendLine("Base A: ${blendBaseAestheticA.name} (${blendBaseAestheticA.subtitle} · material=${blendBaseAestheticA.surfaceTreatment.name} · fuente=${blendBaseAestheticA.typography.displayFont.name})")
                    }
                    if (blendBaseAestheticB != null) {
                        appendLine("Base B para fusionar: ${blendBaseAestheticB.name} (${blendBaseAestheticB.subtitle} · material=${blendBaseAestheticB.surfaceTreatment.name} · fuente=${blendBaseAestheticB.typography.displayFont.name})")
                    }
                    if (tavilyWebContext.isNotBlank()) {
                        appendLine("Investigación web real obtenida con Tavily (usa estos colores, materiales, tipografía, referentes e historia reales):")
                        appendLine(tavilyWebContext)
                    } else if (creative == null) {
                        _uiState.value.researchDossier?.let { d ->
                            appendLine("Contexto investigado de '${d.topic}': ${d.visualCharacteristics} | ${d.designPhilosophy}")
                        }
                    }
                    if (references.isNotEmpty()) {
                        appendLine("Analiza las imágenes adjuntas (colores exactos, materiales, tipografía, iluminación, composición) e intégralas en el sistema visual.")
                    }
                    appendLine()
                    appendLine("Contrato JSON EXACTO obligatorio (incluye TODAS estas claves en un solo objeto JSON):")
                    appendLine("name (string), subtitle (string), era (string), originSummary (string), visualPhilosophy (string), materials (array string), principles (array string),")
                    appendLine("backgroundHex, backgroundSecondaryHex, surfaceHex, surfaceElevatedHex, primaryHex, onPrimaryHex, secondaryHex, tertiaryHex, textPrimaryHex, textSecondaryHex, borderHex, glowHex, intelAccentHex, atelierAccentHex, musicAccentHex, singulusAccentHex (todos #RRGGBB con contraste WCAG legible),")
                    appendLine("surfaceAlpha (0.45..1.0), isDark (boolean),")
                    appendLine("displayFont / bodyFont / monoFont uno de: ${OrbitFontChoice.entries.joinToString { it.name }},")
                    appendLine("uppercaseHeaders (boolean), displayWeight (300..900), fontScale (0.85..1.25), displayScaleMultiplier (0.95..1.35), displayLetterSpacingSp (-1.5..3.0),")
                    appendLine("cardCornerDp (0..30), cutCorners (boolean), hardShadowOffsetDp (0..6), borderWidthDp (0.6..3.2),")
                    appendLine("frameStyle uno de: ${AestheticFrameStyle.entries.joinToString { it.name }},")
                    appendLine("surfaceTreatment uno de: ${SurfaceTreatment.entries.joinToString { it.name }},")
                    appendLine("surfaceTexture uno de: ${SurfaceTextureOverlay.entries.joinToString { it.name }},")
                    appendLine("textureIntensity (0..1), patternIntensity (0..1), gradientAngleDeg (0..360), gradientIntensity (0..1), glowIntensity (0..1), specularHighlightStrength (0..1), vignetteStrength (0..0.75),")
                    appendLine("iconStyleName (OUTLINED|FILLED|ROUNDED|SHARP), ornamentStyle uno de: ${AestheticOrnamentStyle.entries.joinToString { it.name }},")
                    appendLine("motionStyle (${MotionStyle.entries.joinToString { it.name }}), speedMultiplier (0.5..1.6), pressBounceScale (0.88..1.0),")
                    appendLine("densityMultiplier (0.75..1.3), screenPaddingDp (10..24), itemGapDp (6..20),")
                    appendLine("homeLayout (${HomeLayoutStyle.entries.joinToString { it.name }}), navChrome (${NavChromeStyle.entries.joinToString { it.name }}), navPositionName (LEFT|RIGHT|TOP|BOTTOM), navWidthDp (54..80), navShowLabels (boolean),")
                    appendLine("searchBarStyleName (FROSTED_PILL|OUTLINED_BOX|MINIMAL_LINE|SOLID_CARD), logoPositionName (CENTER|LEFT|RIGHT), pillarColumns (1..4),")
                    appendLine("backgroundPattern (${BackgroundPattern.entries.joinToString { it.name }}),")
                    appendLine("Diseña también un salvapantallas propio para Workflows: workflowSaverMotif (${WorkflowSaverMotif.entries.joinToString { it.name }}), workflowSaverPace (0.25..1.0, lento sin destellos) y workflowSaverDensity (3..10). Debe coincidir con la paleta de la estética. No generes URLs ni código.")
                    appendLine("intelligenceChatLayout (BUBBLES|TERMINAL|EDITORIAL), musicPlayerLayout (COSMIC_CARD|VINYL_ORBIT|STUDIO_DECK|MINIMAL_BAR), musicControlStyle (FILLED_CIRCLE|GLASS_PILL|OUTLINE_SHARP), singulusGalleryLayout (LIST|GRID|SPOTLIGHT), atelierCatalogLayout (CARDS|COMPACT_GRID|MAGAZINE).")
                    appendLine("IMPORTANTE: Diferencia radicalmente esta estética en paleta, tipografía, frameStyle, textura, bordes y layout según lo investigado.")
                }

                val jsonStr = if (creative != null && creative.modelId.isNotBlank()) {
                    val model = container.openRouterClient.resolveTextModel(creative.modelId)
                    require(references.isEmpty() || model.supportsVision) { "El modelo elegido no admite imágenes." }
                    val response = container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                        model = model, history = emptyList(), userPrompt = prompt,
                        attachedBitmaps = references, temperature = 0.6, maxTokens = 8192,
                        allowAutonomousTavilyTool = false, canAffordSearchTokens = { false },
                        onToolStatus = {}, systemPrompt = com.example.core.g5.g5IntegrationPrompt(container.appContext, currentUserId,
                            "Diseñador de Atelier. Devuelve exclusivamente un objeto JSON válido.")
                    ).content
                    val first = response.indexOf('{')
                    val last = response.lastIndexOf('}')
                    require(first >= 0 && last > first) { "El modelo no devolvió JSON." }
                    JSONObject(response.substring(first, last + 1)).toString()
                } else container.geminiAi.generateStructuredJson(
                    prompt = com.example.core.g5.g5IntegrationPrompt(container.appContext, currentUserId, prompt),
                    schema = schema, attachedBitmaps = references, maxTokens = 8192
                )
                val parsed = parseSynthesizedPackageJson(
                    jsonStr = jsonStr,
                    newId = newId,
                    cleanPrompt = clean,
                    blendA = blendBaseAestheticA,
                    blendB = blendBaseAestheticB
                )
                if (usedSources.isNotEmpty()) {
                    parsed.copy(
                        sourceAttribution = "Tavily Web (${usedSources.size} fuentes) + Atelier AI",
                        relatedAesthetics = (parsed.relatedAesthetics + usedSources.take(3).map { it.title.take(40) }).distinct()
                    )
                } else {
                    parsed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AtelierVM", "AI synthesis failed, using guaranteed deterministic local synthesizer", e)
                if (creative != null && creative.modelId.isNotBlank()) throw e
                usedLocalFallback = true
                synthesisErrorMsg = e.localizedMessage
                buildDeterministicFallbackPackage(clean, blendBaseAestheticA, blendBaseAestheticB, newId)
            }

            var pkg = (if (enforceCoherence) enforceAestheticCoherence(rawPkg) else rawPkg).let {
                it.copy(workflowSaver = it.resolvedWorkflowSaver())
            }

            var art: Bitmap? = null
            if (generateConceptArt) {
                _uiState.update { it.copy(statusMessage = "Generando arte conceptual con Nano Banana 2.1...") }
                art = runCatching {
                    container.geminiAi.generatePortraitImage(
                        "Abstract digital aesthetic moodboard artwork for '${pkg.name}': ${pkg.visualPhilosophy}. Colors ${pkg.colors.backgroundHex}, ${pkg.colors.primaryHex}, ${pkg.colors.secondaryHex}. High design quality, no text."
                    )
                }.getOrNull()
                if (art != null) {
                    val artId = if (creative != null) "creative_art_${java.util.UUID.randomUUID()}" else pkg.id
                    val savedArtUri = container.atelierStore.persistConceptArtwork(artId, art)
                    if (!savedArtUri.isNullOrBlank()) {
                        pkg = pkg.copy(customWallpaperUri = savedArtUri)
                    }
                }
            }

            if (creative != null) {
                val generated = pkg.copy(
                    id = creative.packageDraft.id, isBuiltIn = false,
                    sourceAttribution = if (usedLocalFallback) "Atelier · síntesis local" else "Atelier · ${creative.modelId.ifBlank { "Gemini" }}${if (usedSources.isNotEmpty()) " · Tavily (${usedSources.size})" else ""}"
                )
                _creativeDraft.update { draft -> draft?.edit(generated) }
                if (_uiState.value.previewPackage?.id == generated.id) startPreview(generated)
                _uiState.update { it.copy(
                    statusMessage = if (usedLocalFallback) "Propuesta local aproximada (Gemini no disponible)." else "Nueva propuesta en Canvas: ${generated.name}",
                    errorMessage = if (usedLocalFallback) synthesisErrorMsg else null
                ) }
            } else _uiState.update { state ->
                val nextUndo = (listOf(state.editingPackage) + state.undoStack).take(15)
                state.copy(
                    isSynthesizing = false,
                    editingPackage = pkg,
                    previewPackage = pkg,
                    undoStack = nextUndo,
                    conceptArtworkBitmap = art,
                    errorMessage = if (usedLocalFallback && !synthesisErrorMsg.isNullOrBlank()) {
                        "La IA en la nube falló ($synthesisErrorMsg). Se aplicó una síntesis local aproximada."
                    } else null,
                    statusMessage = when {
                        usedLocalFallback -> "Síntesis local aplicada para '${pkg.name}' (revisa tu Gemini API Key o conexión en Llaves)."
                        generateConceptArt && art == null -> "Estética '${pkg.name}' lista y previsualizada (arte conceptual omitido por red)."
                        usedSources.isNotEmpty() -> "Estética '${pkg.name}' generada con ${usedSources.size} fuentes de Tavily Web y previsualizada."
                        tavilyNotice != null -> "Estética '${pkg.name}' generada ($tavilyNotice)."
                        else -> "Transformación lista y previsualizada: '${pkg.name}'."
                    }
                )
            }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "No se pudo generar la estética. Comprueba el modelo, sus capacidades, las llaves y la conexión.") }
            } finally {
                loadedReferences.forEach { it.recycle() }
                _uiState.update { it.copy(isSynthesizing = false) }
            }
        }
    }

    private fun parseSynthesizedPackageJson(
        jsonStr: String,
        newId: String,
        cleanPrompt: String,
        blendA: AestheticPackage?,
        blendB: AestheticPackage?
    ): AestheticPackage {
        val o = JSONObject(jsonStr)
        fun JSONArray?.toList(): List<String> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }

        val primary = sanitizeHex(o.optString("primaryHex"), "#38BDF8")
        val cardCorner = o.optInt("cardCornerDp", 18).coerceIn(0, 30)
        return AestheticPackage(
            id = newId,
            name = o.optString("name", "Estética ORBIT").ifBlank { "Estética ORBIT" }.take(60),
            subtitle = o.optString("subtitle", cleanPrompt.take(120)).take(160),
            era = o.optString("era", "Atelier AI").take(60),
            originSummary = o.optString("originSummary", cleanPrompt).take(1500),
            culturalAssociations = "Sintetizado por Atelier Transformation Engine",
            visualPhilosophy = o.optString("visualPhilosophy", "").take(1500),
            materials = o.optJSONArray("materials").toList().take(8),
            principles = o.optJSONArray("principles").toList().take(6),
            relatedAesthetics = listOfNotNull(blendA?.name, blendB?.name),
            variations = emptyList(),
            sourceAttribution = "Atelier AI Transformation Engine · ORBIT",
            colors = AestheticColorTokens(
                backgroundHex = sanitizeHex(o.optString("backgroundHex"), "#080C18"),
                backgroundSecondaryHex = sanitizeHex(o.optString("backgroundSecondaryHex"), "#11182C"),
                surfaceHex = sanitizeHex(o.optString("surfaceHex"), "#141C2E"),
                surfaceElevatedHex = sanitizeHex(o.optString("surfaceElevatedHex"), "#1E2942"),
                surfaceAlpha = o.optDouble("surfaceAlpha", 0.88).toFloat().coerceIn(0.45f, 1.0f),
                primaryHex = primary,
                onPrimaryHex = sanitizeHex(o.optString("onPrimaryHex"), "#FFFFFF"),
                secondaryHex = sanitizeHex(o.optString("secondaryHex"), "#F59E0B"),
                tertiaryHex = sanitizeHex(o.optString("tertiaryHex"), "#A78BFA"),
                textPrimaryHex = sanitizeHex(o.optString("textPrimaryHex"), "#F8FAFC"),
                textSecondaryHex = sanitizeHex(o.optString("textSecondaryHex"), "#94A3B8"),
                borderHex = sanitizeHex(o.optString("borderHex"), "#2B3A55"),
                glowHex = sanitizeHex(o.optString("glowHex"), primary),
                isDark = o.optBoolean("isDark", true)
            ),
            typography = AestheticTypographyTokens(
                displayFont = OrbitFontChoice.fromString(o.optString("displayFont")),
                bodyFont = OrbitFontChoice.fromString(o.optString("bodyFont")),
                monoFont = OrbitFontChoice.fromString(o.optString("monoFont")),
                uppercaseHeaders = o.optBoolean("uppercaseHeaders", false),
                displayLetterSpacingSp = o.optDouble("displayLetterSpacingSp", -0.2).toFloat().coerceIn(-1.5f, 3f),
                displayWeight = o.optInt("displayWeight", 700).coerceIn(300, 900),
                bodyWeight = 400,
                fontScale = o.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
                displayScaleMultiplier = o.optDouble("displayScaleMultiplier", 1.12).toFloat().coerceIn(0.95f, 1.38f)
            ),
            shapes = AestheticShapeTokens(
                cardCornerDp = cardCorner,
                buttonCornerDp = (cardCorner - 2).coerceIn(0, 26),
                chipCornerDp = (cardCorner / 2).coerceIn(2, 22),
                borderWidthDp = o.optDouble("borderWidthDp", 1.2).toFloat().coerceIn(0.5f, 3.5f),
                borderAlpha = 0.72f,
                cutCorners = o.optBoolean("cutCorners", false),
                hardShadowOffsetDp = o.optInt("hardShadowOffsetDp", 0).coerceIn(0, 6)
            ),
            lighting = AestheticLightingTokens(
                shadowElevationDp = if (o.optInt("hardShadowOffsetDp", 0) > 0) 0 else 8,
                glowIntensity = o.optDouble("glowIntensity", 0.5).toFloat().coerceIn(0f, 1f),
                gradientAngleDeg = o.optDouble("gradientAngleDeg", 152.0).toFloat().coerceIn(0f, 360f),
                gradientIntensity = o.optDouble("gradientIntensity", 0.9).toFloat().coerceIn(0f, 1f),
                specularHighlightStrength = o.optDouble("specularHighlightStrength", 0.48).toFloat().coerceIn(0f, 1f),
                vignetteStrength = o.optDouble("vignetteStrength", 0.08).toFloat().coerceIn(0f, 0.75f),
                blurTintStrength = 0.55f
            ),
            iconography = AestheticIconographyTokens(
                iconStyleName = o.optString("iconStyleName", "OUTLINED").uppercase().takeIf { it in setOf("OUTLINED", "FILLED", "ROUNDED", "SHARP") } ?: "OUTLINED",
                iconSizeDp = 22,
                ornamentStyle = AestheticOrnamentStyle.fromString(o.optString("ornamentStyle"))
            ),
            motion = AestheticMotionTokens(
                speedMultiplier = o.optDouble("speedMultiplier", 1.0).toFloat().coerceIn(0.5f, 1.6f),
                pressBounceScale = o.optDouble("pressBounceScale", 0.96).toFloat().coerceIn(0.88f, 1.0f),
                enableAmbientAnimation = true
            ),
            layout = AestheticLayoutTokens(
                densityMultiplier = o.optDouble("densityMultiplier", 1.0).toFloat().coerceIn(0.75f, 1.3f),
                screenPaddingDp = o.optInt("screenPaddingDp", 16).coerceIn(10, 26),
                itemGapDp = o.optInt("itemGapDp", 12).coerceIn(6, 20),
                navPositionName = o.optString("navPositionName", "LEFT").uppercase().takeIf { it in setOf("LEFT", "RIGHT", "TOP", "BOTTOM") } ?: "LEFT",
                navWidthDp = o.optInt("navWidthDp", 62).coerceIn(52, 84),
                navShowLabels = o.optBoolean("navShowLabels", false),
                searchBarStyleName = o.optString("searchBarStyleName", "FROSTED_PILL"),
                logoPositionName = o.optString("logoPositionName", "CENTER").uppercase().takeIf { it in setOf("CENTER", "LEFT", "RIGHT") } ?: "CENTER",
                pillarColumns = o.optInt("pillarColumns", 2).coerceIn(1, 4),
                intelligenceChatLayout = o.optString("intelligenceChatLayout", "BUBBLES"),
                musicPlayerLayout = o.optString("musicPlayerLayout", "COSMIC_CARD"),
                musicControlStyle = o.optString("musicControlStyle", "FILLED_CIRCLE"),
                singulusGalleryLayout = o.optString("singulusGalleryLayout", "LIST"),
                atelierCatalogLayout = o.optString("atelierCatalogLayout", "CARDS"),
                surfaceTexture = SurfaceTextureOverlay.fromString(o.optString("surfaceTexture")),
                textureIntensity = o.optDouble("textureIntensity", 0.35).toFloat().coerceIn(0f, 1f),
                patternIntensity = o.optDouble("patternIntensity", 0.85).toFloat().coerceIn(0f, 1f)
            ),
            surfaceTreatment = SurfaceTreatment.fromString(o.optString("surfaceTreatment")),
            homeLayout = HomeLayoutStyle.fromString(o.optString("homeLayout")),
            navChrome = NavChromeStyle.fromString(o.optString("navChrome")),
            backgroundPattern = BackgroundPattern.fromString(o.optString("backgroundPattern")),
            motionStyle = MotionStyle.fromString(o.optString("motionStyle")),
            departmentAccents = DepartmentAccents(
                intelligenceHex = sanitizeHex(o.optString("intelAccentHex"), "#38BDF8"),
                atelierHex = sanitizeHex(o.optString("atelierAccentHex"), "#F472B6"),
                musicHex = sanitizeHex(o.optString("musicAccentHex"), "#10B981"),
                singulusHex = sanitizeHex(o.optString("singulusAccentHex"), "#F59E0B")
            ),
            frameStyle = AestheticFrameStyle.fromString(o.optString("frameStyle"))
                ?: AestheticFrameStyle.inferFrom(
                    ornamentStyle = AestheticOrnamentStyle.fromString(o.optString("ornamentStyle")),
                    surfaceTreatment = SurfaceTreatment.fromString(o.optString("surfaceTreatment")),
                    hardShadowOffsetDp = o.optInt("hardShadowOffsetDp", 0),
                    cardCornerDp = cardCorner
                ),
            isBuiltIn = false,
            workflowSaver = WorkflowSaverStyle.fromModel(o, BackgroundPattern.fromString(o.optString("backgroundPattern")))
        )
    }

    private fun buildDeterministicFallbackPackage(
        prompt: String,
        blendA: AestheticPackage?,
        blendB: AestheticPackage?,
        id: String = "custom_${System.currentTimeMillis()}"
    ): AestheticPackage {
        val low = prompt.lowercase()
        val catalog = AestheticCatalog.builtInPackages
        val hashSeed = kotlin.math.abs(low.hashCode())
        val seedBase = when {
            blendA != null -> blendA
            "4 colour" in low || "four color" in low || "4 color" in low || "funky season" in low || "ipod" in low -> AestheticCatalog.fourColours
            "metro" in low || "vector" in low || "pop" in low -> AestheticCatalog.frutigerMetro
            "aero" in low || "agua" in low || "cristal" in low || "eco" in low -> AestheticCatalog.frutigerAero
            "kitsch" in low || "diner" in low || "50" in low || "bauhaus" in low || "retro" in low -> AestheticCatalog.americanKitsch
            "glitter" in low || "bling" in low || "y2k" in low || "rosa" in low || "sparkle" in low -> AestheticCatalog.glitterGraphics
            "lomo" in low || "film" in low || "analóg" in low || "35mm" in low || "cálid" in low -> AestheticCatalog.lomo
            "vapor" in low || "synth" in low || "cyber" in low || "neón" in low || "neon" in low -> AestheticCatalog.vaporwave
            else -> catalog[hashSeed % catalog.size]
        }
        val title = prompt.trim().take(36).ifBlank { "${seedBase.name} Remix" }
        val wantsDark = "oscuro" in low || "dark" in low || "noche" in low || "neón" in low || "neon" in low || "cyber" in low || "goth" in low
        val wantsLight = "blanco" in low || "claro" in low || "papel" in low || "minimal" in low || "luz" in low || "solar" in low

        val colors = when {
            wantsDark && !seedBase.colors.isDark -> AestheticColorTokens(
                backgroundHex = "#090D18",
                backgroundSecondaryHex = "#141D35",
                surfaceHex = "#131B2E",
                surfaceElevatedHex = "#1E2944",
                surfaceAlpha = 0.88f,
                primaryHex = seedBase.colors.primaryHex,
                onPrimaryHex = "#FFFFFF",
                secondaryHex = seedBase.colors.secondaryHex,
                tertiaryHex = seedBase.colors.tertiaryHex,
                textPrimaryHex = "#F8FAFC",
                textSecondaryHex = "#94A3B8",
                borderHex = seedBase.colors.primaryHex,
                glowHex = seedBase.colors.secondaryHex,
                isDark = true
            )
            wantsLight && seedBase.colors.isDark -> AestheticColorTokens(
                backgroundHex = "#F9FAFB",
                backgroundSecondaryHex = "#E5EDF8",
                surfaceHex = "#FFFFFF",
                surfaceElevatedHex = "#F1F5F9",
                surfaceAlpha = 0.94f,
                primaryHex = seedBase.colors.primaryHex,
                onPrimaryHex = "#FFFFFF",
                secondaryHex = blendB?.colors?.secondaryHex ?: seedBase.colors.secondaryHex,
                tertiaryHex = seedBase.colors.tertiaryHex,
                textPrimaryHex = "#0F172A",
                textSecondaryHex = "#475569",
                borderHex = "#1E293B",
                glowHex = seedBase.colors.primaryHex,
                isDark = false
            )
            blendB != null -> seedBase.colors.copy(
                secondaryHex = blendB.colors.primaryHex,
                tertiaryHex = blendB.colors.secondaryHex
            )
            else -> seedBase.colors
        }

        val fonts = when {
            "pixel" in low -> seedBase.typography.copy(displayFont = OrbitFontChoice.SILKSCREEN)
            "terminal" in low || "mono" in low || "código" in low -> seedBase.typography.copy(displayFont = OrbitFontChoice.JETBRAINS_MONO)
            "editorial" in low || "revista" in low -> seedBase.typography.copy(displayFont = OrbitFontChoice.DM_SERIF_DISPLAY)
            "solar" in low || "natur" in low || "orgánic" in low -> seedBase.typography.copy(displayFont = OrbitFontChoice.FREDOKA)
            else -> seedBase.typography
        }

        val resolvedFrame = when {
            "brutal" in low || "0dp" in low -> AestheticFrameStyle.BRUTALIST_INK_BLOCK
            "win95" in low || "windows" in low || "crt" in low || "bevel" in low -> AestheticFrameStyle.RETRO_OS_BEVEL
            "lomo" in low || "35mm" in low || "film" in low -> AestheticFrameStyle.LOMO_FILM_STRIP
            "glitter" in low || "bling" in low || "y2k" in low -> AestheticFrameStyle.GLITTER_Y2K_BLING
            "diner" in low || "kitsch" in low || "cromo" in low -> AestheticFrameStyle.KITSCH_DINER_CHROME
            "metro" in low || "vector" in low -> AestheticFrameStyle.METRO_VECTOR_POP
            "aero" in low || "gel" in low || "agua" in low -> AestheticFrameStyle.AERO_AQUA_GLASS
            else -> seedBase.frameStyle
        }

        return enforceAestheticCoherence(
            seedBase.copy(
                id = id,
                name = title.replaceFirstChar { it.uppercase() },
                subtitle = "Síntesis local · ${prompt.take(90)}",
                era = "Atelier Local",
                heroDrawableKey = "",
                customWallpaperUri = "",
                colors = colors,
                typography = fonts,
                frameStyle = resolvedFrame,
                isBuiltIn = false
            )
        )
    }

    fun refineByConversation(instruction: String) {
        val current = _uiState.value.editingPackage
        val prompt = """
            Sistema visual actual '${current.name}':
            - Superficie=${current.surfaceTreatment.name}, Textura=${current.layout.surfaceTexture.name}, Ornamento=${current.iconography.ornamentStyle.name}, Marco=${current.frameStyle.name}
            - Colores: fondo=${current.colors.backgroundHex}, superficie=${current.colors.surfaceHex}, primario=${current.colors.primaryHex}, secundario=${current.colors.secondaryHex}
            - Tipografía: display=${current.typography.displayFont.name}, body=${current.typography.bodyFont.name}, escala=${current.typography.fontScale}
            - Layout: home=${current.homeLayout.name}, nav=${current.layout.navPositionName}/${current.navChrome.name}, chat=${current.layout.intelligenceChatLayout}, music=${current.layout.musicPlayerLayout}
            - Geometría: card=${current.shapes.cardCornerDp}dp, cutCorners=${current.shapes.cutCorners}, hardShadow=${current.shapes.hardShadowOffsetDp}dp

            Refinamiento solicitado por el usuario: "$instruction"
            Genera la versión refinada aplicando exactamente los cambios pedidos y preservando la identidad del resto.
        """.trimIndent()
        synthesizeAestheticPackage(
            description = prompt,
            blendBaseAestheticA = current,
            blendBaseAestheticB = null,
            generateConceptArt = false,
            enforceCoherence = true,
            useWebTavily = false
        )
    }

    private fun sanitizeHex(raw: String, fallback: String): String {
        val clean = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(clean)) clean else fallback
    }

    companion object {
        fun provideFactory(container: OrbitContainer, userId: String?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AtelierViewModel(container, userId) }
            }
    }
}


