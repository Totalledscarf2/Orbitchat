package com.example.atelier

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.firebase.AtelierAestheticDoc
import com.example.core.firebase.OrbitUserProfile
import com.example.core.network.AiModelDescriptor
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
    val selectedGenerationModel: AiModelDescriptor? = null,
    val isRefreshingModels: Boolean = false,
    val modelCatalogMessage: String? = null,
    val researchDossier: AestheticResearchDossier? = null,
    val isSynthesizing: Boolean = false,
    val lastOriginalCreationId: String? = null,
    val isLabEditing: Boolean = false,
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

    val generationModels: StateFlow<List<AiModelDescriptor>> = container.aiModelCatalog.models
        .map { models -> models.filter { model ->
            model.provider in setOf("firebase_ai", "openrouter") &&
                model.modalityLabel.substringAfter("->", "text").split('+', ',').any { it.trim().equals("text", ignoreCase = true) }
        } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectGenerationModel(model: AiModelDescriptor) {
        if (_uiState.value.isResearching || _uiState.value.isSynthesizing) return
        _uiState.update { it.copy(selectedGenerationModel = model, errorMessage = null) }
    }

    fun refreshGenerationModels() {
        if (_uiState.value.isRefreshingModels) return
        _uiState.update { it.copy(isRefreshingModels = true, modelCatalogMessage = null) }
        viewModelScope.launch {
            try {
                val result = container.aiModelCatalog.refresh()
                _uiState.update { it.copy(modelCatalogMessage = result.message) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(modelCatalogMessage = error.localizedMessage ?: "No se pudo actualizar el catálogo.") }
            } finally {
                _uiState.update { it.copy(isRefreshingModels = false) }
            }
        }
    }

    private fun requireGenerationModel(references: List<Bitmap>): AiModelDescriptor? {
        val state = _uiState.value
        if (state.isResearching || state.isSynthesizing) return null
        val selected = state.selectedGenerationModel
        val error = when {
            selected == null -> "Elige un modelo para Atelier."
            selected.provider == "openrouter" && !SecretsConfig.isOpenRouterConfigured ->
                "Configura tu clave de OpenRouter en Llaves para usar ${selected.id}."
            references.isNotEmpty() && !selected.supportsVision ->
                "${selected.id} no admite referencias visuales. Cambia de modelo o quita las imágenes."
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return null
        }
        return selected
    }

    private suspend fun generateAtelierJson(
        model: AiModelDescriptor,
        prompt: String,
        properties: Map<String, Schema>,
        references: List<Bitmap>,
        maxTokens: Int = 4096
    ): JSONObject {
        val raw = when (model.provider) {
            "firebase_ai" -> container.geminiAi.generateStructuredJson(
                prompt = prompt,
                schema = Schema.obj(properties = properties),
                attachedBitmaps = references,
                maxTokens = maxTokens,
                modelId = model.id
            )
            "openrouter" -> container.openRouterClient.chatCompletionWithOptionalTavilyTool(
                model = model,
                history = emptyList(),
                userPrompt = buildString {
                    appendLine(prompt)
                    appendLine()
                    appendLine("Devuelve solo un objeto JSON válido, sin comentarios ni Markdown. Usa estas claves exactas: ${properties.keys.joinToString()}.")
                    appendLine("Usa listas de cadenas para materials, principles y variations si aparecen entre las claves. Los valores de escala, intensidad, grados, pesos, columnas, padding, dimensiones y bordes son números. isDark, uppercaseHeaders, cutCorners y navShowLabels son booleanos.")
                },
                attachedBitmaps = references,
                temperature = 0.55,
                maxTokens = maxTokens,
                allowAutonomousTavilyTool = false,
                canAffordSearchTokens = { false },
                onToolStatus = {},
                systemPrompt = "Eres el motor de diseño de Atelier. Devuelve exclusivamente el objeto JSON solicitado."
            ).content
            else -> error("El proveedor ${model.provider} no está disponible en Atelier.")
        }
        val trimmed = raw.trim()
        val content = if (trimmed.startsWith("```") && trimmed.endsWith("```")) {
            trimmed.removePrefix("```").removeSuffix("```").trim()
                .replaceFirst(Regex("(?i)^json\\s*"), "")
        } else trimmed
        return runCatching { JSONObject(content.trim()) }
            .getOrElse { throw IllegalStateException("El modelo ${model.id} no devolvió un objeto JSON válido.", it) }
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
        if (_uiState.value.isSynthesizing) return
        _uiState.update { state ->
            val nextUndo = if (state.editingPackage != pkg) {
                (listOf(state.editingPackage) + state.undoStack).take(15)
            } else state.undoStack
            state.copy(editingPackage = pkg, previewPackage = pkg, undoStack = nextUndo, isLabEditing = true, lastOriginalCreationId = null, conceptArtworkBitmap = null)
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
                    isLabEditing = it.isLabEditing && it.editingPackage.id == readyPkg.id,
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
            if (remaining < mode.baseCostTokens.toLong()) {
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
        val references = _uiState.value.referenceImages
        val model = requireGenerationModel(references) ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResearching = true,
                    errorMessage = null,
                    statusMessage = if (useWebTavily && SecretsConfig.isTavilyConfigured) {
                        "Buscando '$clean' en la web con Tavily..."
                    } else {
                        "Investigando '$clean' con ${model.id}…"
                    }
                )
            }
            try {
                val lookup = if (useWebTavily) {
                    runCatching { fetchTavilyAestheticContext(clean, TavilySearchMode.EXHAUSTIVO) }
                        .getOrElse { err ->
                            if (err is CancellationException) throw err
                            TavilyAestheticLookup(
                                emptyList(),
                                "",
                                "Tavily falló (${err.localizedMessage?.take(80) ?: "red"}); investigado con IA."
                            )
                        }
                } else {
                    TavilyAestheticLookup(emptyList(), "", null)
                }

                val properties = mapOf(
                    "era" to Schema.string(),
                    "documentedOrigins" to Schema.string(),
                    "visualCharacteristics" to Schema.string(),
                    "designPhilosophy" to Schema.string(),
                    "materials" to Schema.array(Schema.string()),
                    "variations" to Schema.array(Schema.string()),
                    "aiCreativeInterpretation" to Schema.string()
                )
                val prompt = buildString {
                    appendLine("Investiga a profundidad la estética digital/visual: \"$clean\".")
                    if (lookup.webContext.isNotBlank()) {
                        appendLine("Fuentes reales recuperadas por Tavily (Aesthetics Wiki / web):")
                        appendLine(lookup.webContext)
                    }
                    if (references.isNotEmpty()) {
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

                val obj = generateAtelierJson(model, prompt, properties, references)
                check(obj.optString("visualCharacteristics").isNotBlank() && obj.optString("designPhilosophy").isNotBlank()) {
                    "${model.id} devolvió un dossier incompleto."
                }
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
                Log.e("AtelierVM", "Atelier research failed for ${model.id}", e)
                _uiState.update {
                    it.copy(isResearching = false, statusMessage = null, errorMessage = e.localizedMessage ?: "No se pudo investigar con ${model.id}.")
                }
            }
        }
    }

    fun applyCoherenceToEditing() {
        updateEditingPackage { enforceAestheticCoherence(it) }
        _uiState.update { it.copy(statusMessage = "Coherencia estética y contraste WCAG aplicados.") }
    }

    fun createNewAesthetic(
        description: String,
        generateConceptArt: Boolean,
        enforceCoherence: Boolean = true,
        useWebTavily: Boolean = SecretsConfig.isTavilyConfigured
    ) = synthesizeAestheticPackage(
        description, null, null, generateConceptArt, enforceCoherence, useWebTavily,
        originalCreation = true
    )

    fun fuseAesthetics(
        description: String,
        first: AestheticPackage,
        second: AestheticPackage,
        generateConceptArt: Boolean,
        enforceCoherence: Boolean,
        useWebTavily: Boolean
    ) {
        if (first.id == second.id) return
        synthesizeAestheticPackage(description, first, second, generateConceptArt, enforceCoherence, useWebTavily)
    }

    fun synthesizeAestheticPackage(
        description: String,
        blendBaseAestheticA: AestheticPackage?,
        blendBaseAestheticB: AestheticPackage?,
        generateConceptArt: Boolean,
        enforceCoherence: Boolean = true,
        useWebTavily: Boolean = SecretsConfig.isTavilyConfigured,
        originalCreation: Boolean = false
    ) {
        val clean = description.trim()
        val references = _uiState.value.referenceImages
        if (clean.isBlank() && references.isEmpty()) return
        val model = requireGenerationModel(references) ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizing = true,
                    errorMessage = null,
                    statusMessage = if (useWebTavily && SecretsConfig.isTavilyConfigured && clean.isNotBlank()) {
                        "Investigando '$clean' en Tavily Web antes de sintetizar..."
                    } else {
                        "Sintetizando con ${model.id}…"
                    },
                    conceptArtworkBitmap = null
                )
            }
            val newId = "custom_${System.currentTimeMillis()}"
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
                    val lookup = runCatching { fetchTavilyAestheticContext(clean, TavilySearchMode.BUSCA) }
                        .getOrElse { err ->
                            if (err is CancellationException) throw err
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
                it.copy(statusMessage = "Sintetizando con ${model.id}…")
            }

            val rawPkg: AestheticPackage = try {
                val properties = mapOf(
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

                val prompt = buildString {
                    appendLine("Diseña una transformación estética integral y fiel en 10 dimensiones para la app móvil ORBIT.")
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
                    } else {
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
                    appendLine("intelligenceChatLayout (BUBBLES|TERMINAL|EDITORIAL), musicPlayerLayout (COSMIC_CARD|VINYL_ORBIT|STUDIO_DECK|MINIMAL_BAR), musicControlStyle (FILLED_CIRCLE|GLASS_PILL|OUTLINE_SHARP), singulusGalleryLayout (LIST|GRID|SPOTLIGHT), atelierCatalogLayout (CARDS|COMPACT_GRID|MAGAZINE).")
                    appendLine("IMPORTANTE: Diferencia radicalmente esta estética en paleta, tipografía, frameStyle, textura, bordes y layout según lo investigado.")
                }

                val obj = generateAtelierJson(model, prompt, properties, references, maxTokens = 8192)
                check(obj.optString("name").isNotBlank() && obj.optString("primaryHex").matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                    "${model.id} devolvió una estética incompleta o una paleta inválida."
                }
                val parsed = parseSynthesizedPackageJson(
                    o = obj,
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
                Log.w("AtelierVM", "Atelier synthesis failed for ${model.id}", e)
                _uiState.update {
                    it.copy(isSynthesizing = false, statusMessage = null, errorMessage = e.localizedMessage ?: "No se pudo generar la estética con ${model.id}.")
                }
                return@launch
            }

            var pkg = if (enforceCoherence) enforceAestheticCoherence(rawPkg) else rawPkg

            var art: Bitmap? = null
            if (generateConceptArt) {
                _uiState.update { it.copy(statusMessage = "Generando arte conceptual por separado con Gemini Nano Banana 3…") }
                art = try {
                    container.geminiAi.generatePortraitImage(
                        "Abstract digital aesthetic moodboard artwork for '${pkg.name}': ${pkg.visualPhilosophy}. Colors ${pkg.colors.backgroundHex}, ${pkg.colors.primaryHex}, ${pkg.colors.secondaryHex}. High design quality, no text."
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w("AtelierVM", "Optional concept art failed", error)
                    null
                }
                if (art != null) {
                    val savedArtUri = try {
                        container.atelierStore.persistConceptArtwork(pkg.id, art)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.w("AtelierVM", "Optional concept art could not be saved", error)
                        null
                    }
                    if (!savedArtUri.isNullOrBlank()) {
                        pkg = pkg.copy(customWallpaperUri = savedArtUri)
                    }
                }
            }

            _uiState.update { state ->
                val nextUndo = (listOf(state.editingPackage) + state.undoStack).take(15)
                state.copy(
                    isSynthesizing = false,
                    editingPackage = pkg,
                    lastOriginalCreationId = pkg.id.takeIf { originalCreation },
                    isLabEditing = !originalCreation,
                    previewPackage = pkg,
                    undoStack = nextUndo,
                    conceptArtworkBitmap = art,
                    errorMessage = null,
                    statusMessage = when {
                        generateConceptArt && art == null -> "Estética '${pkg.name}' lista con ${model.id}; no se pudo generar el arte conceptual opcional."
                        usedSources.isNotEmpty() -> "Estética '${pkg.name}' lista con ${model.id} y ${usedSources.size} fuentes de Tavily."
                        tavilyNotice != null -> "Estética '${pkg.name}' lista con ${model.id}. $tavilyNotice"
                        else -> "Transformación '${pkg.name}' lista con ${model.id}."
                    }
                )
            }
        }
    }

    private fun parseSynthesizedPackageJson(
        o: JSONObject,
        newId: String,
        cleanPrompt: String,
        blendA: AestheticPackage?,
        blendB: AestheticPackage?
    ): AestheticPackage {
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
            isBuiltIn = false
        )
    }

    fun refineByConversation(instruction: String) {
        if (!_uiState.value.isLabEditing || instruction.isBlank()) return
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
