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
                editingPackage = coherent,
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

    fun researchAesthetic(topic: String, useWebTavily: Boolean) {
        val clean = topic.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResearching = true, errorMessage = null, statusMessage = null) }
            try {
                var sources: List<TavilySource> = emptyList()
                var webContext = ""
                var fallbackNotice: String? = null
                if (useWebTavily) {
                    val remaining = profile.value?.searchTokensRemaining ?: 0L
                    if (!currentUserId.isNullOrBlank() && SecretsConfig.isTavilyConfigured && remaining >= 3L) {
                        val tavilyRes = container.tavilyClient.search(
                            "$clean aesthetic Aesthetics Wiki history visual elements typography interfaces",
                            TavilySearchMode.EXHAUSTIVO
                        )
                        container.firestoreRepo.recordTavilySearchCharge(
                            query = "Atelier research: $clean",
                            mode = TavilySearchMode.EXHAUSTIVO.firestoreMode,
                            tokensToDeduct = tavilyRes.actualTokensConsumed.toLong(),
                            resultCount = tavilyRes.sources.size.toLong(),
                            succeeded = true
                        ).getOrThrow()
                        sources = tavilyRes.sources
                        webContext = tavilyRes.sources.joinToString("\n\n") { s ->
                            "Fuente: ${s.title} (${s.url})\n${s.snippet}"
                        }
                    } else {
                        fallbackNotice = if (currentUserId.isNullOrBlank()) {
                            "Modo invitado: dossier investigado directamente con IA integrada (sin tokens web Tavily)."
                        } else if (!SecretsConfig.isTavilyConfigured) {
                            "Tavily no configurado: dossier generado con IA integrada."
                        } else {
                            "Tokens Tavily insuficientes: dossier generado con IA integrada."
                        }
                    }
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
                    if (webContext.isNotBlank()) {
                        appendLine("Fuentes recuperadas (Aesthetics Wiki / web):")
                        appendLine(webContext)
                    }
                    if (_uiState.value.referenceImages.isNotEmpty()) {
                        appendLine("El usuario adjuntó imágenes de referencia visual; analiza su composición, materiales, colores, tipografía, iluminación y jerarquía.")
                    }
                    appendLine("Distingue claramente entre información histórica documentada ('documentedOrigins') e interpretación creativa para una app móvil ('aiCreativeInterpretation'). Responde en español.")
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
                    sources = sources
                )
                _uiState.update {
                    it.copy(
                        isResearching = false,
                        researchDossier = dossier,
                        statusMessage = fallbackNotice ?: "Dossier de '$clean' listo."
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
                    variations = listOf("${clean} Luminoso", "${clean} Oscuro / Neón"),
                    aiCreativeInterpretation = "Propuesta lista para materializar en el Estudio 10D y ajustar en vivo.",
                    sources = emptyList()
                )
                _uiState.update {
                    it.copy(
                        isResearching = false,
                        researchDossier = localDossier,
                        statusMessage = "Dossier generado en modo local por conectividad limitada."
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
        enforceCoherence: Boolean = true
    ) {
        val clean = description.trim()
        if (clean.isBlank() && _uiState.value.referenceImages.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizing = true,
                    errorMessage = null,
                    statusMessage = "Sintetizando transformación estética en 10 dimensiones...",
                    conceptArtworkBitmap = null
                )
            }
            val newId = "custom_${System.currentTimeMillis()}"
            var usedLocalFallback = false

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
                    appendLine("Diseña una transformación estética integral en 10 dimensiones (Interfaz, Tipografía, Geometría, Materiales, Iluminación, Iconografía, Fondos, Animaciones, Componentes y Distribución) para la plataforma móvil ORBIT.")
                    if (clean.isNotBlank()) appendLine("Instrucción del usuario: \"$clean\"")
                    if (blendBaseAestheticA != null) {
                        appendLine("Base A: ${blendBaseAestheticA.name} (${blendBaseAestheticA.subtitle} · material=${blendBaseAestheticA.surfaceTreatment.name} · fuente=${blendBaseAestheticA.typography.displayFont.name})")
                    }
                    if (blendBaseAestheticB != null) {
                        appendLine("Base B para fusionar: ${blendBaseAestheticB.name} (${blendBaseAestheticB.subtitle} · material=${blendBaseAestheticB.surfaceTreatment.name} · fuente=${blendBaseAestheticB.typography.displayFont.name})")
                    }
                    _uiState.value.researchDossier?.let { d ->
                        appendLine("Contexto investigado de '${d.topic}': ${d.visualCharacteristics} | ${d.designPhilosophy}")
                    }
                    if (_uiState.value.referenceImages.isNotEmpty()) {
                        appendLine("Analiza las imágenes adjuntas (colores, materiales, tipografía, iluminación, composición) e intégralas en el sistema visual.")
                    }
                    appendLine("Reglas obligatorias:")
                    appendLine("- No te limites a cambiar colores: elige también frameStyle (AERO_AQUA_GLASS, METRO_VECTOR_POP, KITSCH_DINER_CHROME, GLITTER_Y2K_BLING, LOMO_FILM_STRIP, RETRO_OS_BEVEL, BRUTALIST_INK_BLOCK o CLEAN) y displayScaleMultiplier (0.95..1.35), transparencia (surfaceAlpha 0.45..1.0), espaciados (screenPaddingDp 10..24, itemGapDp 6..20), logoPositionName, navPositionName, musicControlStyle, layouts de pilares, textura, ornamento y movimiento.")
                    appendLine("- Alto contraste legible WCAG entre backgroundHex/surfaceHex y textPrimaryHex, y entre primaryHex y onPrimaryHex. Todos los colores en formato #RRGGBB.")
                    appendLine("- cardCornerDp 0..30; borderWidthDp 0.6..3.2; hardShadowOffsetDp 0 (o 2..5 para estilos retro diner / brutalist / pop); pillarColumns 1..4.")
                }

                val jsonStr = container.geminiAi.generateStructuredJson(
                    prompt = prompt,
                    schema = schema,
                    attachedBitmaps = _uiState.value.referenceImages
                )
                parseSynthesizedPackageJson(
                    jsonStr = jsonStr,
                    newId = newId,
                    cleanPrompt = clean,
                    blendA = blendBaseAestheticA,
                    blendB = blendBaseAestheticB
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AtelierVM", "AI synthesis failed, using guaranteed deterministic local synthesizer", e)
                usedLocalFallback = true
                buildDeterministicFallbackPackage(clean, blendBaseAestheticA, blendBaseAestheticB, newId)
            }

            var pkg = if (enforceCoherence) enforceAestheticCoherence(rawPkg) else rawPkg

            var art: Bitmap? = null
            if (generateConceptArt) {
                _uiState.update { it.copy(statusMessage = "Generando arte conceptual con Nano Banana 2.1...") }
                art = runCatching {
                    container.geminiAi.generatePortraitImage(
                        "Abstract digital aesthetic moodboard artwork for '${pkg.name}': ${pkg.visualPhilosophy}. Colors ${pkg.colors.backgroundHex}, ${pkg.colors.primaryHex}, ${pkg.colors.secondaryHex}. High design quality, no text."
                    )
                }.getOrNull()
                if (art != null) {
                    val savedArtUri = container.atelierStore.persistConceptArtwork(pkg.id, art)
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
                    previewPackage = pkg,
                    undoStack = nextUndo,
                    conceptArtworkBitmap = art,
                    statusMessage = if (usedLocalFallback) {
                        "Síntesis local garantizada aplicada para '${pkg.name}' (IA en la nube no disponible en este momento)."
                    } else if (generateConceptArt && art == null) {
                        "Estética '${pkg.name}' lista y previsualizada (arte conceptual omitido por timeout/red)."
                    } else {
                        "Transformación lista y previsualizada: '${pkg.name}'."
                    }
                )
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
            isBuiltIn = false
        )
    }

    private fun buildDeterministicFallbackPackage(
        prompt: String,
        blendA: AestheticPackage?,
        blendB: AestheticPackage?,
        id: String = "custom_${System.currentTimeMillis()}"
    ): AestheticPackage {
        val low = prompt.lowercase()
        val seedBase = when {
            blendA != null -> blendA
            "4 colour" in low || "four color" in low || "4 color" in low || "funky season" in low || "ipod" in low -> AestheticCatalog.fourColours
            "metro" in low || "vector" in low || "pop" in low -> AestheticCatalog.frutigerMetro
            "aero" in low || "agua" in low || "cristal" in low || "eco" in low -> AestheticCatalog.frutigerAero
            "kitsch" in low || "diner" in low || "50" in low || "bauhaus" in low || "retro" in low -> AestheticCatalog.americanKitsch
            "glitter" in low || "bling" in low || "y2k" in low || "rosa" in low || "sparkle" in low -> AestheticCatalog.glitterGraphics
            "lomo" in low || "film" in low || "analóg" in low || "35mm" in low || "cálid" in low -> AestheticCatalog.lomo
            "vapor" in low || "synth" in low || "cyber" in low || "neón" in low || "neon" in low -> AestheticCatalog.vaporwave
            else -> AestheticCatalog.frutigerAero
        }
        val title = prompt.trim().take(36).ifBlank { "${seedBase.name} Remix" }
        val wantsDark = "oscuro" in low || "dark" in low || "noche" in low || "neón" in low || "neon" in low || "cyber" in low
        val wantsLight = "blanco" in low || "claro" in low || "papel" in low || "minimal" in low || "luz" in low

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
            - Superficie=${current.surfaceTreatment.name}, Textura=${current.layout.surfaceTexture.name}, Ornamento=${current.iconography.ornamentStyle.name}
            - Colores: fondo=${current.colors.backgroundHex}, superficie=${current.colors.surfaceHex}, primario=${current.colors.primaryHex}, secundario=${current.colors.secondaryHex}
            - Tipografía: display=${current.typography.displayFont.name}, body=${current.typography.bodyFont.name}, escala=${current.typography.fontScale}
            - Layout: home=${current.homeLayout.name}, nav=${current.layout.navPositionName}/${current.navChrome.name}, chat=${current.layout.intelligenceChatLayout}, music=${current.layout.musicPlayerLayout}
            - Geometría: card=${current.shapes.cardCornerDp}dp, cutCorners=${current.shapes.cutCorners}, hardShadow=${current.shapes.hardShadowOffsetDp}dp

            Refinamiento solicitado por el usuario: "$instruction"
            Genera la versión refinada aplicando exactamente los cambios pedidos y preservando la identidad del resto.
        """.trimIndent()
        synthesizeAestheticPackage(prompt, current, null, generateConceptArt = false, enforceCoherence = true)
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
