package com.example.customization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.atelier.AestheticPackage
import com.example.core.OrbitContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomizationUiNotice(
    val message: String? = null,
    val isError: Boolean = false
)

@OptIn(FlowPreview::class)
class OrbitCustomizationViewModel(
    private val container: OrbitContainer,
    private val currentUserId: String? = null
) : ViewModel() {

    private val _activeProfile = MutableStateFlow(OrbitPresetProfiles.cosmicGlass)
    val activeProfile: StateFlow<OrbitThemeProfile> = _activeProfile.asStateFlow()

    private val _customProfiles = MutableStateFlow<List<OrbitThemeProfile>>(emptyList())
    val customProfiles: StateFlow<List<OrbitThemeProfile>> = _customProfiles.asStateFlow()

    private val _notice = MutableStateFlow(CustomizationUiNotice())
    val notice: StateFlow<CustomizationUiNotice> = _notice.asStateFlow()

    private var loadedFromStore = false
    @Volatile
    private var lastCloudActiveJson: String? = null

    init {
        viewModelScope.launch {
            val saved = container.customizationStore.stateFlow.first()
            _activeProfile.value = saved.activeProfile
            _customProfiles.value = saved.customProfiles
            loadedFromStore = true

            val uid = currentUserId
            if (!uid.isNullOrBlank()) {
                launch {
                    var seededActiveState = false
                    container.firestoreRepo.observeCustomizationState(uid)
                        .catch { error ->
                            if (error is CancellationException) throw error
                        }
                        .collect { cloudDoc ->
                            if (cloudDoc == null) {
                                if (!seededActiveState) {
                                    seededActiveState = true
                                    val localCurrent = _activeProfile.value
                                    lastCloudActiveJson = localCurrent.toJsonString()
                                    container.firestoreRepo.saveCustomizationState(localCurrent)
                                }
                            } else {
                                seededActiveState = true
                                val parsed = OrbitThemeProfile.fromJsonString(
                                    cloudDoc.activeProfileJson,
                                    cloudDoc.activeProfileId
                                )
                                if (parsed != null) {
                                    val normalized = parsed.toJsonString()
                                    if (normalized != lastCloudActiveJson && normalized != _activeProfile.value.toJsonString()) {
                                        lastCloudActiveJson = normalized
                                        _activeProfile.value = parsed
                                        container.customizationStore.saveActiveProfile(parsed)
                                    } else {
                                        lastCloudActiveJson = normalized
                                    }
                                }
                            }
                        }
                }

                launch {
                    var seededCustomProfiles = false
                    container.firestoreRepo.observeStyleProfiles(uid)
                        .catch { error ->
                            if (error is CancellationException) throw error
                        }
                        .collect { cloudDocs ->
                            val parsedCloud = cloudDocs.mapNotNull { doc ->
                                OrbitThemeProfile.fromJsonString(doc.profilePayloadJson, doc.id)?.copy(
                                    id = doc.id,
                                    name = doc.name.ifBlank { "Estilo ORBIT" },
                                    description = doc.description,
                                    isBuiltIn = false
                                )
                            }
                            if (!seededCustomProfiles) {
                                seededCustomProfiles = true
                                val cloudIds = parsedCloud.map { it.id }.toSet()
                                val localOnly = _customProfiles.value.filter { it.id !in cloudIds }
                                if (localOnly.isNotEmpty()) {
                                    localOnly.forEach { container.firestoreRepo.saveStyleProfile(it) }
                                    val merged = parsedCloud + localOnly
                                    _customProfiles.value = merged
                                    container.customizationStore.saveCustomProfiles(merged)
                                    return@collect
                                }
                            }
                            _customProfiles.value = parsedCloud
                            container.customizationStore.saveCustomProfiles(parsedCloud)
                        }
                }
            }
        }

        viewModelScope.launch {
            _activeProfile
                .debounce(260L)
                .collect { profile ->
                    if (loadedFromStore) {
                        container.customizationStore.saveActiveProfile(profile)
                        if (!currentUserId.isNullOrBlank()) {
                            val json = profile.toJsonString()
                            if (json != lastCloudActiveJson) {
                                lastCloudActiveJson = json
                                container.firestoreRepo.saveCustomizationState(profile)
                            }
                        }
                    }
                }
        }
    }

    fun updateActiveProfile(transform: (OrbitThemeProfile) -> OrbitThemeProfile) {
        _activeProfile.update { current -> transform(current) }
    }

    fun updateGlobal(transform: (GlobalVisualConfig) -> GlobalVisualConfig) {
        updateActiveProfile { it.copy(global = transform(it.global)) }
    }

    fun updateNav(transform: (NavConfig) -> NavConfig) {
        updateActiveProfile { it.copy(nav = transform(it.nav)) }
    }

    fun updateSearch(transform: (SearchBarConfig) -> SearchBarConfig) {
        updateActiveProfile { it.copy(search = transform(it.search)) }
    }

    fun updateHome(transform: (HomeDesktopConfig) -> HomeDesktopConfig) {
        updateActiveProfile { it.copy(home = transform(it.home)) }
    }

    fun moveHomeWidget(fromIndex: Int, toIndex: Int) {
        updateHome { home ->
            if (fromIndex !in home.widgets.indices || toIndex !in home.widgets.indices || fromIndex == toIndex) {
                return@updateHome home
            }
            val list = home.widgets.toMutableList()
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            home.copy(widgets = list)
        }
    }

    fun addWidget(type: HomeWidgetType) {
        updateHome { home ->
            val existing = home.widgets.firstOrNull { it.type == type }
            if (existing != null) {
                home.copy(widgets = home.widgets.map { if (it.id == existing.id) it.copy(visible = true) else it })
            } else {
                val newWidget = HomeWidgetConfig(
                    id = "w_${type.name.lowercase()}_${System.currentTimeMillis() % 10000}",
                    type = type,
                    title = type.defaultTitle,
                    visible = true,
                    sizeSpan = 2,
                    heightDp = 140
                )
                home.copy(widgets = home.widgets + newWidget)
            }
        }
    }

    fun removeOrHideWidget(widgetId: String) {
        updateHome { home ->
            home.copy(widgets = home.widgets.map { if (it.id == widgetId) it.copy(visible = false) else it })
        }
    }

    fun moveNavItem(fromIndex: Int, toIndex: Int) {
        updateNav { nav ->
            if (fromIndex !in nav.itemOrder.indices || toIndex !in nav.itemOrder.indices || fromIndex == toIndex) {
                return@updateNav nav
            }
            val list = nav.itemOrder.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            nav.copy(itemOrder = list)
        }
    }

    // Individual component resets
    fun resetGlobalColors() {
        val base = OrbitPresetProfiles.cosmicGlass.global
        updateGlobal {
            it.copy(
                primaryHex = base.primaryHex,
                onPrimaryHex = base.onPrimaryHex,
                secondaryHex = base.secondaryHex,
                tertiaryHex = base.tertiaryHex,
                backgroundHex = base.backgroundHex,
                backgroundSecondaryHex = base.backgroundSecondaryHex,
                surfaceHex = base.surfaceHex,
                surfaceElevatedHex = base.surfaceElevatedHex,
                textPrimaryHex = base.textPrimaryHex,
                textSecondaryHex = base.textSecondaryHex,
                borderHex = base.borderHex,
                glowHex = base.glowHex,
                isDark = base.isDark,
                backgroundGradient = base.backgroundGradient,
                cardGradient = base.cardGradient
            )
        }
        postNotice("Colores y gradientes restablecidos.")
    }

    fun resetTypography() {
        val base = OrbitPresetProfiles.cosmicGlass.global
        updateGlobal {
            it.copy(
                displayFont = base.displayFont,
                bodyFont = base.bodyFont,
                monoFont = base.monoFont,
                fontScale = base.fontScale,
                displayWeight = base.displayWeight,
                bodyWeight = base.bodyWeight,
                letterSpacingSp = base.letterSpacingSp,
                uppercaseHeaders = base.uppercaseHeaders
            )
        }
        postNotice("Tipografía restablecida.")
    }

    fun resetBordersAndMaterials() {
        val base = OrbitPresetProfiles.cosmicGlass.global
        updateGlobal {
            it.copy(
                cardCornerDp = base.cardCornerDp,
                buttonCornerDp = base.buttonCornerDp,
                chipCornerDp = base.chipCornerDp,
                borderWidthDp = base.borderWidthDp,
                borderAlpha = base.borderAlpha,
                cutCorners = base.cutCorners,
                materialType = base.materialType,
                surfaceAlpha = base.surfaceAlpha,
                shadowElevationDp = base.shadowElevationDp,
                hardShadowOffsetDp = base.hardShadowOffsetDp,
                glowIntensity = base.glowIntensity,
                blurTintStrength = base.blurTintStrength,
                wallpaperBlurDp = base.wallpaperBlurDp
            )
        }
        postNotice("Materiales y bordes restablecidos.")
    }

    fun resetNavigation() {
        updateActiveProfile { it.copy(nav = OrbitPresetProfiles.cosmicGlass.nav) }
        postNotice("Navegación restablecida.")
    }

    fun resetHomeDesktop() {
        updateActiveProfile {
            it.copy(
                home = OrbitPresetProfiles.cosmicGlass.home,
                search = OrbitPresetProfiles.cosmicGlass.search
            )
        }
        postNotice("Escritorio de inicio restablecido.")
    }

    fun resetPillar(pillar: String) {
        updateActiveProfile {
            when (pillar) {
                "intelligence" -> it.copy(intelligence = IntelligencePillarSettings())
                "atelier" -> it.copy(atelier = AtelierPillarSettings())
                "music" -> it.copy(music = MusicPlayerPillarSettings())
                "singulus" -> it.copy(singulus = SingulusPillarSettings())
                else -> it
            }
        }
        postNotice("Configuración de $pillar restablecida.")
    }

    // Profile & Preset System
    fun applyFullProfile(profile: OrbitThemeProfile) {
        _activeProfile.value = profile
        postNotice("Perfil '${profile.name}' aplicado a todo ORBIT.")
    }

    fun applyAestheticPackage(pkg: AestheticPackage) {
        val converted = OrbitPresetProfiles.fromAestheticPackage(pkg, _activeProfile.value)
        _activeProfile.value = converted
        postNotice("Estética '${pkg.name}' aplicada al sistema.")
    }

    fun applyProfileToSinglePillar(sourceProfile: OrbitThemeProfile, targetPillar: String) {
        val g = sourceProfile.global
        val newOverride = PillarOverrideConfig(
            useIndependentTheme = true,
            customPrimaryHex = g.primaryHex,
            customBgHex = g.backgroundHex,
            customSurfaceHex = g.surfaceHex,
            customTextHex = g.textPrimaryHex,
            materialOverride = g.materialType,
            cornerDpOverride = g.cardCornerDp,
            densityOverride = g.densityMultiplier,
            appliedProfileId = sourceProfile.name
        )
        updateActiveProfile { current ->
            when (targetPillar) {
                "intelligence" -> current.copy(intelligence = current.intelligence.copy(override = newOverride))
                "atelier" -> current.copy(atelier = current.atelier.copy(override = newOverride))
                "music" -> current.copy(music = current.music.copy(override = newOverride))
                "singulus" -> current.copy(singulus = current.singulus.copy(override = newOverride))
                else -> current
            }
        }
        postNotice("'${sourceProfile.name}' aplicado solo al pilar ${targetPillar.uppercase()}.")
    }

    fun saveCurrentAsProfile(name: String, description: String = "Perfil visual creado por el usuario") {
        val cleanName = name.trim().ifBlank { "Mi ORBIT ${System.currentTimeMillis() % 1000}" }
        val newId = "user_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24)}_${System.currentTimeMillis() % 10000}"
        val saved = _activeProfile.value.copy(
            id = newId,
            name = cleanName,
            description = description.trim().ifBlank { "Perfil visual personalizado" },
            isBuiltIn = false
        )
        _activeProfile.value = saved
        val updatedList = (_customProfiles.value.filterNot { it.id == newId } + saved)
        _customProfiles.value = updatedList
        viewModelScope.launch {
            container.customizationStore.saveActiveProfile(saved)
            container.customizationStore.saveCustomProfiles(updatedList)
            if (!currentUserId.isNullOrBlank()) {
                lastCloudActiveJson = saved.toJsonString()
                container.firestoreRepo.saveCustomizationState(saved)
                container.firestoreRepo.saveStyleProfile(saved)
            }
        }
        postNotice("Perfil '$cleanName' guardado.")
    }

    fun createBlankProfile(name: String) {
        val blank = OrbitPresetProfiles.cosmicGlass.copy(
            id = "blank_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "Nuevo Tema ORBIT" },
            description = "Tema creado desde cero",
            isBuiltIn = false
        )
        val updatedList = _customProfiles.value + blank
        _customProfiles.value = updatedList
        _activeProfile.value = blank
        viewModelScope.launch {
            container.customizationStore.saveActiveProfile(blank)
            container.customizationStore.saveCustomProfiles(updatedList)
            if (!currentUserId.isNullOrBlank()) {
                lastCloudActiveJson = blank.toJsonString()
                container.firestoreRepo.saveCustomizationState(blank)
                container.firestoreRepo.saveStyleProfile(blank)
            }
        }
        postNotice("Tema '${blank.name}' creado y activado.")
    }

    fun duplicateProfile(source: OrbitThemeProfile, newName: String) {
        val copy = source.copy(
            id = "dup_${System.currentTimeMillis()}",
            name = newName.trim().ifBlank { "${source.name} (Copia)" },
            isBuiltIn = false
        )
        val updatedList = _customProfiles.value + copy
        _customProfiles.value = updatedList
        _activeProfile.value = copy
        viewModelScope.launch {
            container.customizationStore.saveActiveProfile(copy)
            container.customizationStore.saveCustomProfiles(updatedList)
            if (!currentUserId.isNullOrBlank()) {
                lastCloudActiveJson = copy.toJsonString()
                container.firestoreRepo.saveCustomizationState(copy)
                container.firestoreRepo.saveStyleProfile(copy)
            }
        }
        postNotice("Duplicado como '${copy.name}'.")
    }

    fun deleteCustomProfile(id: String) {
        val updatedList = _customProfiles.value.filterNot { it.id == id }
        _customProfiles.value = updatedList
        viewModelScope.launch {
            container.customizationStore.saveCustomProfiles(updatedList)
            if (!currentUserId.isNullOrBlank()) {
                container.firestoreRepo.deleteStyleProfile(id)
            }
        }
        postNotice("Perfil eliminado.")
    }

    fun exportActiveProfileJson(): String = _activeProfile.value.toJsonString()

    fun importProfileJson(rawJson: String) {
        val parsed = OrbitThemeProfile.fromJsonString(rawJson)
        if (parsed == null) {
            postNotice("El JSON no corresponde a un perfil ORBIT válido.", isError = true)
            return
        }
        val unique = parsed.copy(id = "imp_${System.currentTimeMillis()}", isBuiltIn = false)
        val updatedList = _customProfiles.value + unique
        _customProfiles.value = updatedList
        _activeProfile.value = unique
        viewModelScope.launch {
            container.customizationStore.saveActiveProfile(unique)
            container.customizationStore.saveCustomProfiles(updatedList)
            if (!currentUserId.isNullOrBlank()) {
                lastCloudActiveJson = unique.toJsonString()
                container.firestoreRepo.saveCustomizationState(unique)
                container.firestoreRepo.saveStyleProfile(unique)
            }
        }
        postNotice("Tema '${unique.name}' importado y aplicado.")
    }

    fun clearNotice() {
        _notice.value = CustomizationUiNotice()
    }

    private fun postNotice(msg: String, isError: Boolean = false) {
        _notice.value = CustomizationUiNotice(msg, isError)
    }

    companion object {
        fun provideFactory(
            container: OrbitContainer,
            userId: String? = null
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { OrbitCustomizationViewModel(container, userId) }
            }
    }
}
