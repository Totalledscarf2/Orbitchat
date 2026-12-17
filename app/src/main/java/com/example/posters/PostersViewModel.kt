package com.example.posters

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.atelier.AestheticCatalog
import com.example.atelier.AestheticPackage
import com.example.atelier.OrbitFontChoice
import com.example.core.OrbitContainer
import com.example.core.firebase.OrbitFirestoreRepository
import com.example.core.local.PosterLocalStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class PosterStudioSection(val label: String) {
    HUB("Estudio"),
    BRIEF("Brief & ADN"),
    EDITOR("Mesa de Edición")
}

data class PostersStudioUiState(
    val activeSection: PosterStudioSection = PosterStudioSection.HUB,
    val currentBrief: PosterBrief = PosterBrief(),
    val editingProject: PosterProject? = null,
    val workingRevision: PosterRevision? = null,
    val activeBitmap: Bitmap? = null,
    val selectedLayerId: String? = null,
    val isLoading: Boolean = false,
    val loadingPhaseLabel: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class PostersViewModel(
    private val appContext: Context,
    private val aiEngine: PosterAiEngine,
    private val localStore: PosterLocalStore,
    private val firestoreRepo: OrbitFirestoreRepository,
    private val uid: String?
) : ViewModel() {

    val projects: StateFlow<List<PosterProject>> = localStore.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collections: StateFlow<List<PosterCollection>> = localStore.collectionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(PostersStudioUiState())
    val uiState: StateFlow<PostersStudioUiState> = _uiState.asStateFlow()

    private fun currentRevisionSnapshot(): PosterRevision? =
        _uiState.value.workingRevision ?: _uiState.value.editingProject?.activeRevision

    suspend fun loadPosterModels() = aiEngine.loadPosterModels()

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun selectSection(section: PosterStudioSection) {
        _uiState.update { it.copy(activeSection = section, errorMessage = null) }
    }

    fun startNewPosterWithAesthetic(pkg: AestheticPackage? = null) {
        val chosen = pkg ?: AestheticCatalog.frutigerMetro
        val freshBrief = PosterBrief(
            aestheticBindings = listOf(AestheticBlendWeight(chosen.id, chosen.name, 1f))
        )
        _uiState.update {
            it.copy(
                activeSection = PosterStudioSection.BRIEF,
                currentBrief = freshBrief,
                editingProject = null,
                workingRevision = null,
                activeBitmap = null,
                selectedLayerId = null,
                statusMessage = "Estética ${chosen.name} vinculada al nuevo brief.",
                errorMessage = null
            )
        }
    }

    fun loadTemplateIntoBrief(template: PosterTemplate) {
        _uiState.update {
            it.copy(
                activeSection = PosterStudioSection.BRIEF,
                currentBrief = template.brief,
                editingProject = null,
                workingRevision = null,
                activeBitmap = null,
                selectedLayerId = null,
                statusMessage = "Plantilla '${template.name}' cargada en el brief.",
                errorMessage = null
            )
        }
    }

    fun updateBrief(transform: (PosterBrief) -> PosterBrief) {
        _uiState.update { it.copy(currentBrief = transform(it.currentBrief)) }
    }

    fun toggleAestheticInFusion(pkg: AestheticPackage) {
        updateBrief { brief ->
            val exists = brief.aestheticBindings.any { it.aestheticId == pkg.id }
            val next = if (exists) {
                if (brief.aestheticBindings.size <= 1) brief.aestheticBindings
                else brief.aestheticBindings.filterNot { it.aestheticId == pkg.id }
            } else {
                (brief.aestheticBindings + AestheticBlendWeight(pkg.id, pkg.name, 0.5f)).take(3)
            }
            brief.copy(aestheticBindings = next)
        }
    }

    fun updateAestheticWeight(aestheticId: String, weight: Float) {
        updateBrief { brief ->
            brief.copy(
                aestheticBindings = brief.aestheticBindings.map {
                    if (it.aestheticId == aestheticId) it.copy(weight = weight.coerceIn(0.1f, 1f)) else it
                }
            )
        }
    }

    fun parseFreeformIdea(freeformText: String, availableAesthetics: List<AestheticPackage>) {
        if (freeformText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Escribe una descripción libre para que la IA la interprete.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingPhaseLabel = "Interpretando intención creativa y brief...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val parsed = aiEngine.parseFreeformIdeaToBrief(
                    freeformText = freeformText,
                    currentBrief = _uiState.value.currentBrief,
                    availableAesthetics = availableAesthetics
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadingPhaseLabel = "",
                        currentBrief = parsed,
                        statusMessage = "Brief autocompletado por IA. Ajusta cualquier detalle antes de generar."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = "Tiempo de espera agotado al interpretar tu idea.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PostersVM", "parseFreeformIdea failed", e)
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = e.localizedMessage ?: "No se pudo interpretar el brief.")
                }
            }
        }
    }

    fun generatePosterFromBrief(availableAesthetics: List<AestheticPackage>) {
        val brief = _uiState.value.currentBrief
        if (brief.mainTitle.isBlank() && brief.freeformIdea.isBlank() && brief.compositionDescription.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ingresa al menos un título principal o describe tu póster.") }
            return
        }
        val initialBrief = if (brief.mainTitle.isBlank()) {
            brief.copy(mainTitle = brief.freeformIdea.take(36).ifBlank { "ORBIT POSTER" })
        } else brief

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingPhaseLabel = "1/2 Director de Arte construyendo composición y ADN Atelier...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val normalizedBrief = aiEngine.resolveGenerationBrief(initialBrief)
                val bundle = aiEngine.buildArtDirectionAndLayout(normalizedBrief, availableAesthetics)
                _uiState.update {
                    it.copy(loadingPhaseLabel = "2/2 Renderizando arte visual del póster (30–60s)...")
                }
                val bitmap = aiEngine.renderPosterVisual(
                    brief = normalizedBrief,
                    artDirection = bundle.artDirection
                )

                val projectId = "poster_${UUID.randomUUID().toString().take(8)}"
                val revId = "rev_${UUID.randomUUID().toString().take(8)}"
                val fileName = PosterExportManager.saveRevisionBitmapToLocalFile(
                    context = appContext,
                    projectId = projectId,
                    revisionId = revId,
                    bitmap = bitmap
                )
                val now = System.currentTimeMillis()
                val revision = PosterRevision(
                    id = revId,
                    versionNumber = 1,
                    changeNote = "Creación inicial · ${normalizedBrief.creativeMode.label}",
                    createdAtMillis = now,
                    brief = normalizedBrief,
                    artDirection = bundle.artDirection,
                    artworkFileName = fileName,
                    overlayLayers = bundle.suggestedOverlayLayers,
                    backgroundFilter = bundle.suggestedFilter
                )
                val project = PosterProject(
                    id = projectId,
                    title = normalizedBrief.mainTitle.take(120),
                    collectionId = "",
                    favorite = false,
                    activeRevisionId = revId,
                    revisions = listOf(revision),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                persistProject(project)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadingPhaseLabel = "",
                        activeSection = PosterStudioSection.EDITOR,
                        currentBrief = normalizedBrief,
                        editingProject = project,
                        workingRevision = revision,
                        activeBitmap = bitmap,
                        selectedLayerId = revision.overlayLayers.firstOrNull()?.id,
                        statusMessage = "Póster generado con dirección de arte (${revision.brief.aestheticBindings.joinToString(" + ") { b -> b.aestheticName }})."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = "La generación visual tardó demasiado. Intenta nuevamente.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PostersVM", "generatePosterFromBrief failed", e)
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = e.localizedMessage ?: "Error al generar el póster.")
                }
            }
        }
    }

    fun openProject(project: PosterProject) {
        val activeRev = project.activeRevision ?: project.revisions.lastOrNull()
        viewModelScope.launch {
            val bmp = activeRev?.let {
                PosterExportManager.loadRevisionBitmap(appContext, it.artworkFileName)
            }
            _uiState.update {
                it.copy(
                    activeSection = PosterStudioSection.EDITOR,
                    editingProject = project,
                    workingRevision = activeRev,
                    currentBrief = activeRev?.brief ?: it.currentBrief,
                    activeBitmap = bmp,
                    selectedLayerId = activeRev?.overlayLayers?.firstOrNull()?.id,
                    statusMessage = null,
                    errorMessage = null
                )
            }
        }
    }

    fun selectLayer(layerId: String?) {
        _uiState.update { it.copy(selectedLayerId = layerId) }
    }

    fun updateWorkingOverlayLayer(layerId: String, transform: (PosterOverlayLayer) -> PosterOverlayLayer) {
        _uiState.update { state ->
            val rev = state.workingRevision ?: return@update state
            val updatedLayers = rev.overlayLayers.map { if (it.id == layerId) transform(it) else it }
            state.copy(workingRevision = rev.copy(overlayLayers = updatedLayers))
        }
    }

    fun addOverlayLayer(role: PosterOverlayRole, text: String) {
        val rev = currentRevisionSnapshot() ?: return
        val isLightText = true
        val newLayer = PosterOverlayLayer(
            role = role,
            text = text.ifBlank { role.label },
            xFraction = 0.1f,
            yFraction = 0.45f,
            widthFraction = 0.8f,
            fontChoice = rev.overlayLayers.firstOrNull()?.fontChoice ?: OrbitFontChoice.SYNE,
            fontSizeSpBase = when (role) {
                PosterOverlayRole.MAIN_TITLE -> 40f
                PosterOverlayRole.SUBTITLE -> 20f
                PosterOverlayRole.BADGE -> 13f
                else -> 15f
            },
            bold = role == PosterOverlayRole.MAIN_TITLE || role == PosterOverlayRole.BADGE,
            uppercase = role == PosterOverlayRole.BADGE || role == PosterOverlayRole.METADATA,
            colorHex = if (isLightText) "#FFFFFF" else "#101828",
            pillBackgroundHex = if (role == PosterOverlayRole.BADGE) (rev.artDirection.suggestedPaletteHex.getOrNull(1) ?: "#0084E8") else ""
        )
        _uiState.update {
            it.copy(
                workingRevision = rev.copy(overlayLayers = rev.overlayLayers + newLayer),
                selectedLayerId = newLayer.id
            )
        }
    }

    fun removeOverlayLayer(layerId: String) {
        _uiState.update { state ->
            val rev = state.workingRevision ?: return@update state
            val remaining = rev.overlayLayers.filterNot { it.id == layerId }
            state.copy(
                workingRevision = rev.copy(overlayLayers = remaining),
                selectedLayerId = if (state.selectedLayerId == layerId) remaining.firstOrNull()?.id else state.selectedLayerId
            )
        }
    }

    fun reorderLayerPriority(layerId: String, bringToFront: Boolean) {
        _uiState.update { state ->
            val rev = state.workingRevision ?: return@update state
            val target = rev.overlayLayers.firstOrNull { it.id == layerId } ?: return@update state
            val others = rev.overlayLayers.filterNot { it.id == layerId }
            val reordered = if (bringToFront) others + target else listOf(target) + others
            state.copy(workingRevision = rev.copy(overlayLayers = reordered))
        }
    }

    fun updateBackgroundFilter(transform: (PosterBackgroundFilter) -> PosterBackgroundFilter) {
        _uiState.update { state ->
            val rev = state.workingRevision ?: return@update state
            state.copy(workingRevision = rev.copy(backgroundFilter = transform(rev.backgroundFilter)))
        }
    }

    fun switchTextStrategyInEditor(strategy: PosterTextStrategy, availableAesthetics: List<AestheticPackage>) {
        val rev = currentRevisionSnapshot() ?: return
        val fusion = PosterAestheticFusionEngine.resolve(rev.brief.aestheticBindings, availableAesthetics)
        val ensuredLayers = if (strategy == PosterTextStrategy.HYBRID_OVERLAY && rev.overlayLayers.isEmpty()) {
            aiEngine.buildDefaultOverlayLayers(
                brief = rev.brief,
                displayFont = fusion.primaryPackage.typography.displayFont,
                bodyFont = fusion.primaryPackage.typography.bodyFont,
                textHex = if (fusion.primaryPackage.colors.isDark) "#FFFFFF" else "#0F172A",
                accentHex = fusion.primaryPackage.colors.primaryHex
            )
        } else rev.overlayLayers
        val updatedRev = rev.copy(
            brief = rev.brief.copy(textStrategy = strategy),
            overlayLayers = ensuredLayers
        )
        _uiState.update {
            it.copy(
                workingRevision = updatedRev,
                currentBrief = updatedRev.brief,
                statusMessage = "Modo tipográfico cambiado a ${strategy.label}."
            )
        }
    }

    fun updateFormatInEditor(format: PosterAspectPreset, customW: Int = 4, customH: Int = 5) {
        val rev = currentRevisionSnapshot() ?: return
        val updatedBrief = rev.brief.copy(
            format = format,
            customWidthRatio = customW.coerceIn(1, 32),
            customHeightRatio = customH.coerceIn(1, 32)
        )
        _uiState.update {
            it.copy(
                workingRevision = rev.copy(brief = updatedBrief),
                currentBrief = updatedBrief,
                statusMessage = "Proporción actualizada a ${format.label}."
            )
        }
    }

    fun commitManualRevision(note: String = "Ajuste de estudio") {
        val project = _uiState.value.editingProject ?: return
        val working = _uiState.value.workingRevision ?: return
        viewModelScope.launch {
            val nextVer = (project.revisions.maxOfOrNull { it.versionNumber } ?: 0) + 1
            val newRevId = "rev_${UUID.randomUUID().toString().take(8)}"
            val newRev = working.copy(
                id = newRevId,
                versionNumber = nextVer,
                changeNote = note,
                createdAtMillis = System.currentTimeMillis()
            )
            val updatedProject = project.copy(
                activeRevisionId = newRevId,
                revisions = (project.revisions + newRev).takeLast(16),
                updatedAtMillis = System.currentTimeMillis()
            )
            persistProject(updatedProject)
            _uiState.update {
                it.copy(
                    editingProject = updatedProject,
                    workingRevision = newRev,
                    statusMessage = "Revisión v$nextVer guardada ($note)."
                )
            }
        }
    }

    fun generateVariationOrVisualEdit(
        editInstruction: String?,
        variationHint: String?,
        keepReference: Boolean,
        availableAesthetics: List<AestheticPackage>
    ) {
        val project = _uiState.value.editingProject ?: return
        val working = currentRevisionSnapshot() ?: return
        val refBitmap = if (keepReference) _uiState.value.activeBitmap else null

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingPhaseLabel = "Generando nueva revisión visual con IA...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val bmp = aiEngine.renderPosterVisual(
                    brief = working.brief,
                    artDirection = working.artDirection,
                    referenceBitmap = refBitmap,
                    editDeltaPrompt = editInstruction,
                    variationSeedHint = variationHint
                )
                val nextVer = (project.revisions.maxOfOrNull { it.versionNumber } ?: 0) + 1
                val newRevId = "rev_${UUID.randomUUID().toString().take(8)}"
                val fileName = PosterExportManager.saveRevisionBitmapToLocalFile(
                    context = appContext,
                    projectId = project.id,
                    revisionId = newRevId,
                    bitmap = bmp
                )
                val note = editInstruction?.take(42) ?: variationHint?.take(42) ?: "Variación visual"
                val newRev = working.copy(
                    id = newRevId,
                    versionNumber = nextVer,
                    changeNote = note,
                    createdAtMillis = System.currentTimeMillis(),
                    artworkFileName = fileName
                )
                val updatedProject = project.copy(
                    activeRevisionId = newRevId,
                    revisions = (project.revisions + newRev).takeLast(16),
                    updatedAtMillis = System.currentTimeMillis()
                )
                persistProject(updatedProject)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadingPhaseLabel = "",
                        editingProject = updatedProject,
                        workingRevision = newRev,
                        activeBitmap = bmp,
                        statusMessage = "Nueva revisión v$nextVer generada."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = "Tiempo agotado al generar variación.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PostersVM", "generateVariation failed", e)
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = e.localizedMessage ?: "Error al modificar la imagen.")
                }
            }
        }
    }

    fun applyNaturalLanguageModification(instruction: String, availableAesthetics: List<AestheticPackage>) {
        if (instruction.isBlank()) return
        val project = _uiState.value.editingProject ?: return
        val working = currentRevisionSnapshot() ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingPhaseLabel = "1/2 Interpretando edición solicitada...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val plan = aiEngine.planNaturalLanguageRevision(working, instruction, availableAesthetics)
                val updatedLayers = working.overlayLayers.map { layer ->
                    var next = layer
                    if (plan.fontChoiceOverride != null && layer.role == PosterOverlayRole.MAIN_TITLE) {
                        next = next.copy(fontChoice = plan.fontChoiceOverride)
                    }
                    if (plan.primaryColorHexOverride != null && (layer.role == PosterOverlayRole.MAIN_TITLE || layer.role == PosterOverlayRole.SUBTITLE)) {
                        next = next.copy(colorHex = plan.primaryColorHexOverride)
                    }
                    next
                }
                val updatedFilter = working.backgroundFilter.copy(
                    tintHex = plan.backgroundTintHex ?: working.backgroundFilter.tintHex,
                    tintStrength = plan.backgroundTintStrength ?: working.backgroundFilter.tintStrength,
                    contrast = plan.contrastMultiplier ?: working.backgroundFilter.contrast,
                    overlayDensity = plan.overlayDensityTarget ?: working.backgroundFilter.overlayDensity
                )
                val updatedStrategy = plan.switchToStrategy ?: working.brief.textStrategy
                val updatedBrief = working.brief.copy(textStrategy = updatedStrategy)

                var nextBitmap = _uiState.value.activeBitmap
                var nextFileName = working.artworkFileName
                val newRevId = "rev_${UUID.randomUUID().toString().take(8)}"

                if (plan.requiresVisualRegeneration) {
                    _uiState.update { it.copy(loadingPhaseLabel = "2/2 Aplicando edición visual con IA...") }
                    val refBmp = if (plan.keepReferenceBitmap) _uiState.value.activeBitmap else null
                    val generated = aiEngine.renderPosterVisual(
                        brief = updatedBrief,
                        artDirection = plan.updatedArtDirection,
                        referenceBitmap = refBmp,
                        editDeltaPrompt = plan.imageEditPrompt
                    )
                    nextBitmap = generated
                    nextFileName = PosterExportManager.saveRevisionBitmapToLocalFile(
                        context = appContext,
                        projectId = project.id,
                        revisionId = newRevId,
                        bitmap = generated
                    )
                }

                val nextVer = (project.revisions.maxOfOrNull { it.versionNumber } ?: 0) + 1
                val newRev = working.copy(
                    id = newRevId,
                    versionNumber = nextVer,
                    changeNote = plan.changeNote,
                    createdAtMillis = System.currentTimeMillis(),
                    brief = updatedBrief,
                    artDirection = plan.updatedArtDirection,
                    artworkFileName = nextFileName,
                    overlayLayers = updatedLayers,
                    backgroundFilter = updatedFilter
                )
                val updatedProject = project.copy(
                    activeRevisionId = newRevId,
                    revisions = (project.revisions + newRev).takeLast(16),
                    updatedAtMillis = System.currentTimeMillis()
                )
                persistProject(updatedProject)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadingPhaseLabel = "",
                        editingProject = updatedProject,
                        workingRevision = newRev,
                        currentBrief = updatedBrief,
                        activeBitmap = nextBitmap,
                        statusMessage = "Revisión v$nextVer aplicada: ${plan.changeNote}"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = "Tiempo agotado al aplicar la modificación.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PostersVM", "applyNaturalLanguageModification failed", e)
                _uiState.update {
                    it.copy(isLoading = false, loadingPhaseLabel = "", errorMessage = e.localizedMessage ?: "No se pudo aplicar la edición.")
                }
            }
        }
    }

    fun restoreRevision(revision: PosterRevision) {
        val project = _uiState.value.editingProject ?: return
        viewModelScope.launch {
            val bmp = PosterExportManager.loadRevisionBitmap(appContext, revision.artworkFileName)
            val updatedProject = project.copy(
                activeRevisionId = revision.id,
                updatedAtMillis = System.currentTimeMillis()
            )
            persistProject(updatedProject)
            _uiState.update {
                it.copy(
                    editingProject = updatedProject,
                    workingRevision = revision,
                    currentBrief = revision.brief,
                    activeBitmap = bmp,
                    selectedLayerId = revision.overlayLayers.firstOrNull()?.id,
                    statusMessage = "Revisión v${revision.versionNumber} restaurada."
                )
            }
        }
    }

    fun toggleFavorite(project: PosterProject) {
        viewModelScope.launch {
            val updated = project.copy(
                favorite = !project.favorite,
                updatedAtMillis = System.currentTimeMillis()
            )
            persistProject(updated)
            if (_uiState.value.editingProject?.id == updated.id) {
                _uiState.update { it.copy(editingProject = updated) }
            }
        }
    }

    fun duplicateProject(project: PosterProject) {
        viewModelScope.launch {
            val newPid = "poster_${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()
            val copy = project.copy(
                id = newPid,
                title = "${project.title} (Copia)".take(140),
                createdAtMillis = now,
                updatedAtMillis = now
            )
            persistProject(copy)
            _uiState.update { it.copy(statusMessage = "Proyecto duplicado: ${copy.title}") }
        }
    }

    fun assignProjectCollection(project: PosterProject, collectionId: String) {
        viewModelScope.launch {
            val updated = project.copy(
                collectionId = collectionId,
                updatedAtMillis = System.currentTimeMillis()
            )
            persistProject(updated)
            if (_uiState.value.editingProject?.id == updated.id) {
                _uiState.update { it.copy(editingProject = updated) }
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            localStore.deleteProject(projectId)
            if (!uid.isNullOrBlank()) {
                firestoreRepo.deletePoster(projectId)
            }
            if (_uiState.value.editingProject?.id == projectId) {
                _uiState.update {
                    it.copy(
                        activeSection = PosterStudioSection.HUB,
                        editingProject = null,
                        workingRevision = null,
                        activeBitmap = null
                    )
                }
            }
        }
    }

    fun createCollection(name: String, description: String, accentHex: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val col = PosterCollection(
                id = "pcol_${UUID.randomUUID().toString().take(8)}",
                name = name.trim().take(80),
                description = description.trim().take(300),
                accentHex = accentHex,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            localStore.upsertCollection(col)
            if (!uid.isNullOrBlank()) {
                firestoreRepo.savePosterCollection(col)
            }
            _uiState.update { it.copy(statusMessage = "Colección '${col.name}' creada.") }
        }
    }

    fun deleteCollection(collectionId: String) {
        viewModelScope.launch {
            localStore.deleteCollection(collectionId)
            if (!uid.isNullOrBlank()) {
                firestoreRepo.deletePosterCollection(collectionId)
            }
        }
    }

    fun exportCurrentPosterToGallery(
        format: PosterExportFormat,
        resolution: PosterExportResolution,
        jpegQuality: Int
    ) {
        val project = _uiState.value.editingProject ?: return
        val rev = currentRevisionSnapshot() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingPhaseLabel = "Exportando póster ${format.extension.uppercase()}...") }
            val result = PosterExportManager.exportToGallery(
                context = appContext,
                project = project,
                revision = rev,
                baseBitmap = _uiState.value.activeBitmap,
                format = format,
                resolution = resolution,
                jpegQuality = jpegQuality
            )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    loadingPhaseLabel = "",
                    statusMessage = result.getOrNull(),
                    errorMessage = result.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun shareCurrentPoster(
        format: PosterExportFormat,
        resolution: PosterExportResolution,
        jpegQuality: Int
    ) {
        val project = _uiState.value.editingProject ?: return
        val rev = currentRevisionSnapshot() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingPhaseLabel = "Preparando archivo ${format.extension.uppercase()}...") }
            val result = PosterExportManager.sharePoster(
                context = appContext,
                project = project,
                revision = rev,
                baseBitmap = _uiState.value.activeBitmap,
                format = format,
                resolution = resolution,
                jpegQuality = jpegQuality
            )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    loadingPhaseLabel = "",
                    errorMessage = result.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    private suspend fun persistProject(project: PosterProject) {
        localStore.upsertProject(project)
        if (!uid.isNullOrBlank()) {
            firestoreRepo.savePoster(project)
        }
    }

    companion object {
        fun provideFactory(container: OrbitContainer, uid: String?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    PostersViewModel(
                        appContext = container.appContext,
                        aiEngine = PosterAiEngine(container.geminiAi, container.openRouterClient),
                        localStore = container.posterStore,
                        firestoreRepo = container.firestoreRepo,
                        uid = uid
                    )
                }
            }
    }
}
