package com.example.wallpapers

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.atelier.AestheticCatalog
import com.example.atelier.AestheticPackage
import com.example.core.OrbitContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WallpapersStudioUiState(
    val currentDesign: WallpaperDesignSchema = AtelierStyleRegistry.buildStarterDesign(AestheticCatalog.frutigerMetro),
    val versionHistory: List<WallpaperDesignSchema> = emptyList(),
    val selectedElementId: String? = null,
    val selectedAesthetic: AestheticPackage = AestheticCatalog.frutigerMetro,
    val compositionStyle: CompositionStylePreset = CompositionStylePreset.BALANCED,
    val customPalette: List<String> = emptyList(),
    val openRouterModelId: String = "",
    val isGenerating: Boolean = false,
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class OrbitWallpapersViewModel(
    private val container: OrbitContainer
) : ViewModel() {

    private val engine = WallpaperTextToDesignEngine(container.geminiAi, container.openRouterClient)

    private val _uiState = MutableStateFlow(WallpapersStudioUiState())
    val uiState: StateFlow<WallpapersStudioUiState> = _uiState.asStateFlow()

    val savedLibrary: StateFlow<List<SavedWallpaperItem>> = container.wallpaperStore.savedLibraryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            val draft = container.wallpaperStore.draftDesignFlow.first()
            val hist = container.wallpaperStore.draftHistoryFlow.first()
            val pkg = AestheticCatalog.findBuiltIn(draft.aestheticId) ?: AestheticCatalog.frutigerMetro
            _uiState.update {
                it.copy(
                    currentDesign = draft,
                    versionHistory = hist,
                    selectedAesthetic = pkg,
                    compositionStyle = draft.compositionStyle
                )
            }
        }
    }

    private fun persistDraft(design: WallpaperDesignSchema, history: List<WallpaperDesignSchema>) {
        viewModelScope.launch {
            container.wallpaperStore.saveDraft(design, history)
        }
    }

    private fun commitDesign(
        newDesign: WallpaperDesignSchema,
        pushPreviousVersion: Boolean = false,
        status: String? = null
    ) {
        _uiState.update { state ->
            val nextHist = if (pushPreviousVersion) {
                (listOf(state.currentDesign) + state.versionHistory).take(10)
            } else {
                state.versionHistory
            }
            persistDraft(newDesign, nextHist)
            state.copy(
                currentDesign = newDesign,
                versionHistory = nextHist,
                selectedElementId = newDesign.elements.firstOrNull { it.id == state.selectedElementId }?.id,
                statusMessage = status ?: state.statusMessage,
                errorMessage = null
            )
        }
    }

    fun selectAesthetic(pkg: AestheticPackage, loadStarterIfEmptyOrRequested: Boolean = true) {
        if (loadStarterIfEmptyOrRequested) {
            val starter = AtelierStyleRegistry.buildStarterDesign(pkg, _uiState.value.currentDesign.aspectPreset)
            _uiState.update { state ->
                val hist = (listOf(state.currentDesign) + state.versionHistory).take(10)
                persistDraft(starter, hist)
                state.copy(
                    selectedAesthetic = pkg,
                    currentDesign = starter,
                    versionHistory = hist,
                    selectedElementId = null,
                    customPalette = emptyList(),
                    statusMessage = "Estética ${pkg.name} cargada en ORBIT Wallpapers."
                )
            }
        } else {
            _uiState.update { it.copy(selectedAesthetic = pkg) }
        }
    }

    fun setCompositionStyle(style: CompositionStylePreset) {
        _uiState.update { it.copy(compositionStyle = style) }
        updateDesign { it.copy(compositionStyle = style) }
    }

    fun setAspectPreset(preset: WallpaperAspectPreset) {
        updateDesign { it.copy(aspectPreset = preset) }
    }

    fun setCustomPaletteColor(index: Int, hex: String) {
        _uiState.update { state ->
            val style = AtelierStyleRegistry.profileFor(state.selectedAesthetic)
            val base = (state.customPalette.ifEmpty { style.paletteHexes.take(4) }).toMutableList()
            while (base.size <= index) base.add("#5CC8FF")
            base[index] = hex
            state.copy(customPalette = base)
        }
    }

    fun clearCustomPalette() {
        _uiState.update { it.copy(customPalette = emptyList()) }
    }

    fun selectElement(elementId: String?) {
        _uiState.update { it.copy(selectedElementId = elementId) }
    }

    fun updateDesign(transform: (WallpaperDesignSchema) -> WallpaperDesignSchema) {
        val updated = transform(_uiState.value.currentDesign)
        commitDesign(updated, pushPreviousVersion = false)
    }

    fun updateElement(elementId: String, transform: (WallpaperElement) -> WallpaperElement) {
        updateDesign { design ->
            design.copy(
                elements = design.elements.map { el -> if (el.id == elementId) transform(el) else el }
            )
        }
    }

    fun addElement(type: WallpaperElementType) {
        val style = AtelierStyleRegistry.profileFor(_uiState.value.selectedAesthetic)
        val palette = _uiState.value.customPalette.ifEmpty { style.paletteHexes }
        val newEl = WallpaperElement(
            id = "el_${System.currentTimeMillis() % 100000}",
            name = type.label,
            type = type,
            x = 0.5f,
            y = 0.5f,
            width = when (type) {
                WallpaperElementType.ARC_SWOOSH, WallpaperElementType.WAVE_BAND -> 0.9f
                WallpaperElementType.ZIGZAG_RIBBON -> 0.72f
                WallpaperElementType.BOTANICAL_LEAF -> 0.24f
                else -> 0.34f
            },
            height = when (type) {
                WallpaperElementType.TEXT_LABEL -> 0.08f
                WallpaperElementType.ZIGZAG_RIBBON -> 0.16f
                WallpaperElementType.ARCH_PORTAL, WallpaperElementType.BOTANICAL_LEAF -> 0.46f
                else -> 0.34f
            },
            fillHex = palette.getOrElse(2) { "#5CC8FF" },
            fillEndHex = palette.getOrElse(3) { "#A78BFA" },
            useGradientFill = type != WallpaperElementType.TEXT_LABEL && type != WallpaperElementType.CONCENTRIC_RINGS,
            strokeHex = palette.lastOrNull() ?: "#FFFFFF",
            strokeWidthFraction = if (type == WallpaperElementType.CONCENTRIC_RINGS || type == WallpaperElementType.GRID_LINES) 0.004f else 0.002f,
            alpha = 0.88f,
            labelText = if (type == WallpaperElementType.TEXT_LABEL) "ORBIT" else ""
        )
        commitDesign(
            _uiState.value.currentDesign.let { it.copy(elements = it.elements + newEl) },
            pushPreviousVersion = true,
            status = "Añadida capa: ${type.label}"
        )
        _uiState.update { it.copy(selectedElementId = newEl.id) }
    }

    fun duplicateElement(elementId: String) {
        val source = _uiState.value.currentDesign.elements.firstOrNull { it.id == elementId } ?: return
        val copy = source.copy(
            id = "el_${System.currentTimeMillis() % 100000}",
            name = "${source.name} (copia)",
            x = (source.x + 0.05f).coerceIn(0.05f, 0.95f),
            y = (source.y + 0.05f).coerceIn(0.05f, 0.95f)
        )
        commitDesign(
            _uiState.value.currentDesign.let { it.copy(elements = it.elements + copy) },
            pushPreviousVersion = true
        )
        _uiState.update { it.copy(selectedElementId = copy.id) }
    }

    fun deleteElement(elementId: String) {
        commitDesign(
            _uiState.value.currentDesign.let { d ->
                d.copy(elements = d.elements.filterNot { it.id == elementId })
            },
            pushPreviousVersion = true,
            status = "Elemento eliminado"
        )
    }

    fun moveElementLayer(elementId: String, delta: Int) {
        updateDesign { design ->
            val list = design.elements.toMutableList()
            val idx = list.indexOfFirst { it.id == elementId }
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx in list.indices && target != idx) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            design.copy(elements = list)
        }
    }

    fun shuffleColorsFromPalette() {
        val style = AtelierStyleRegistry.profileFor(_uiState.value.selectedAesthetic)
        val palette = (_uiState.value.customPalette.ifEmpty { style.paletteHexes }).distinct()
        if (palette.size < 2) return
        val shifted = palette.drop(1) + palette.first()
        commitDesign(
            _uiState.value.currentDesign.let { d ->
                d.copy(
                    background = d.background.copy(
                        colorsHex = listOf(shifted[0], shifted[1 % shifted.size], shifted[2 % shifted.size]).distinct().take(3),
                        lightingHex = shifted[2 % shifted.size]
                    ),
                    elements = d.elements.mapIndexed { i, el ->
                        el.copy(
                            fillHex = shifted[(i + 2) % shifted.size],
                            fillEndHex = shifted[(i + 3) % shifted.size]
                        )
                    }
                )
            },
            pushPreviousVersion = true,
            status = "Combinación cromática rotada"
        )
    }

    fun undoOrRestoreVersion(version: WallpaperDesignSchema? = null) {
        val hist = _uiState.value.versionHistory
        val target = version ?: hist.firstOrNull() ?: return
        val remaining = hist.filterNot { it === target }.take(10)
        _uiState.update { state ->
            persistDraft(target, remaining)
            state.copy(
                currentDesign = target,
                versionHistory = remaining,
                selectedElementId = null,
                statusMessage = "Versión restaurada: ${target.title}"
            )
        }
    }

    suspend fun loadPosterModels() = container.openRouterClient.fetchLiveModels()

    fun selectAiModel(id: String) { _uiState.update { it.copy(openRouterModelId = id) } }

    fun generateWithAi(description: String) {
        val state = _uiState.value
        val style = AtelierStyleRegistry.profileFor(state.selectedAesthetic)
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    statusMessage = "IA diseñando instrucciones visuales (${style.aestheticName})..."
                )
            }
            try {
                val generated = engine.generateDesign(
                    userDescription = description,
                    style = style,
                    compositionStyle = state.compositionStyle,
                    aspectPreset = state.currentDesign.aspectPreset,
                    customPaletteHexes = state.customPalette,
                    modelId = state.openRouterModelId
                )
                commitDesign(
                    generated,
                    pushPreviousVersion = true,
                    status = "Fondo '${generated.title}' generado con ${generated.elements.size} capas editables."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OrbitWallpapersVM", "AI design failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "No se pudo generar el diseño.")
                }
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun modifyCurrentWithAi(instruction: String) {
        val clean = instruction.trim()
        if (clean.isBlank()) return
        val state = _uiState.value
        val style = AtelierStyleRegistry.profileFor(state.selectedAesthetic)
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    statusMessage = "IA ajustando la composición actual..."
                )
            }
            try {
                val modified = engine.modifyDesign(state.currentDesign, style, clean, state.openRouterModelId)
                commitDesign(
                    modified,
                    pushPreviousVersion = true,
                    status = "Diseño actualizado: ${modified.elements.size} elementos."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OrbitWallpapersVM", "AI modify failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "No se pudo modificar el diseño.")
                }
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun generateVariationWithAi() {
        val state = _uiState.value
        val style = AtelierStyleRegistry.profileFor(state.selectedAesthetic)
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    statusMessage = "Creando variación compositiva..."
                )
            }
            try {
                val variant = engine.generateVariation(state.currentDesign, style, state.openRouterModelId)
                commitDesign(
                    variant,
                    pushPreviousVersion = true,
                    status = "Variación generada: ${variant.title}"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OrbitWallpapersVM", "AI variation failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "Error al crear variación.")
                }
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun saveCurrentToLibrary(customTitle: String? = null) {
        viewModelScope.launch {
            val state = _uiState.value
            val finalTitle = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: state.currentDesign.title
            val designToSave = state.currentDesign.copy(title = finalTitle)
            val existing = savedLibrary.value.firstOrNull { it.id == designToSave.id }
            val updatedHistory = if (existing != null) {
                (listOf(existing.design) + existing.versionHistory).take(8)
            } else {
                state.versionHistory.take(5)
            }
            val item = SavedWallpaperItem(
                id = designToSave.id,
                design = designToSave,
                versionHistory = updatedHistory,
                createdAtMs = existing?.createdAtMs ?: System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
            container.wallpaperStore.upsertSavedItem(item)
            commitDesign(designToSave, pushPreviousVersion = false, status = "Guardado en Biblioteca: $finalTitle")
        }
    }

    fun loadSavedItem(item: SavedWallpaperItem) {
        val pkg = AestheticCatalog.findBuiltIn(item.design.aestheticId) ?: _uiState.value.selectedAesthetic
        _uiState.update { state ->
            persistDraft(item.design, item.versionHistory)
            state.copy(
                currentDesign = item.design,
                versionHistory = item.versionHistory,
                selectedAesthetic = pkg,
                compositionStyle = item.design.compositionStyle,
                selectedElementId = null,
                statusMessage = "Cargado: ${item.design.title}"
            )
        }
    }

    fun deleteSavedItem(id: String) {
        viewModelScope.launch {
            container.wallpaperStore.deleteSavedItem(id)
            _uiState.update { it.copy(statusMessage = "Fondo eliminado de tu biblioteca.") }
        }
    }

    fun exportToGallery(context: Context, asJpeg: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null, statusMessage = "Renderizando imagen de alta resolución...") }
            val res = WallpaperExportManager.exportToGallery(context, _uiState.value.currentDesign, asJpeg)
            res.onSuccess { msg ->
                _uiState.update { it.copy(isExporting = false, statusMessage = msg) }
            }.onFailure { err ->
                _uiState.update { it.copy(isExporting = false, errorMessage = err.localizedMessage ?: "Error al exportar imagen.") }
            }
        }
    }

    fun shareExportFile(context: Context, asSvg: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val res = WallpaperExportManager.shareWallpaperFile(context, _uiState.value.currentDesign, asSvg)
            res.onSuccess {
                _uiState.update { it.copy(isExporting = false, statusMessage = if (asSvg) "Archivo SVG listo para compartir." else "Archivo PNG listo para compartir.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isExporting = false, errorMessage = err.localizedMessage ?: "Error al compartir archivo.") }
            }
        }
    }

    fun applyCurrentAsOrbitBackground(
        context: Context,
        onUriReady: (Uri, String) -> Unit
    ) {
        viewModelScope.launch {
            val design = _uiState.value.currentDesign
            _uiState.update { it.copy(isExporting = true, errorMessage = null, statusMessage = "Aplicando fondo a ORBIT...") }
            val res = WallpaperExportManager.saveInternalWallpaperPng(context, design)
            res.onSuccess { uri ->
                onUriReady(uri, design.title)
                _uiState.update { it.copy(isExporting = false, statusMessage = "Fondo '${design.title}' aplicado a todo ORBIT.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isExporting = false, errorMessage = err.localizedMessage ?: "Error al aplicar fondo.") }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun provideFactory(container: OrbitContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { OrbitWallpapersViewModel(container) }
            }
    }
}
