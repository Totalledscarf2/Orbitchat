package com.example.atelier

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.network.SecretsConfig
import com.example.customization.AtelierPillarSettings
import com.example.intelligence.ModelCatalogDialog
import com.example.wallpapers.AtelierStyleRegistry
import com.example.wallpapers.WallpaperAspectPreset
import com.example.wallpapers.WallpaperLiveCanvas

@Composable
fun AtelierScreen(
    viewModel: AtelierViewModel,
    settings: AtelierPillarSettings = AtelierPillarSettings(),
    onJumpToHomePreview: () -> Unit,
    onApplyAestheticToSystem: ((AestheticPackage) -> Unit)? = null,
    onGenerateWallpaperForAesthetic: (AestheticPackage) -> Unit = {},
    onOpenPostersStudio: () -> Unit = {},
    onCreatePosterForAesthetic: (AestheticPackage) -> Unit = {},
    onOpenCustomization: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.atelier

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedPackages by viewModel.savedPackages.collectAsStateWithLifecycle()
    val activeAesthetic by viewModel.activeAesthetic.collectAsStateWithLifecycle()
    val generationModels by viewModel.generationModels.collectAsStateWithLifecycle()
    var showModelPicker by rememberSaveable { mutableStateOf(false) }
    val openModelPicker: () -> Unit = {
        showModelPicker = true
        viewModel.refreshGenerationModels()
    }

    if (showModelPicker) {
        ModelCatalogDialog(
            models = generationModels,
            selectedModel = uiState.selectedGenerationModel,
            isRefreshing = uiState.isRefreshingModels,
            statusMessage = uiState.modelCatalogMessage,
            onRefresh = viewModel::refreshGenerationModels,
            onSelect = { model ->
                viewModel.selectGenerationModel(model)
                showModelPicker = false
            },
            onDismiss = { showModelPicker = false }
        )
    }

    // 0=Explorar, 1=Investigar, 2=Estudio (Auto / Manual / Híbrida), 3=Mi Atelier
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val selectTab: (Int) -> Unit = { tab ->
        if (tab != activeTab) {
            focusManager.clearFocus()
            keyboard?.hide()
            activeTab = tab
        }
    }
    var studioModality by rememberSaveable { mutableStateOf(StudioModality.HYBRID) }
    val context = LocalContext.current

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.addReferenceImage(bmp)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OrbitDepartmentHeader(
            title = "Atelier",
            subtitle = "Motor de Transformación Estética Integral · 10 Dimensiones",
            accent = accent,
            badge = "ACTIVA: ${activeAesthetic.name.uppercase()} · ${activeAesthetic.surfaceTreatment.label}",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenCustomization) {
                        Icon(Icons.Default.Tune, contentDescription = "Personalizar Atelier", tint = accent)
                    }
                    if (uiState.previewPackage != null) {
                        TextButton(onClick = { viewModel.exitPreview() }) {
                            Text("Salir Preview", color = c.secondary)
                        }
                    }
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "Explorar",
                1 to "Investigar",
                2 to "Estudio 10D",
                3 to "Mi Atelier (${savedPackages.size})"
            ).forEach { (idx, label) ->
                OrbitFilterChip(
                    selected = activeTab == idx,
                    onClick = { selectTab(idx) },
                    label = label,
                    accent = accent
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrbitActionButton(
                text = "Wallpapers Studio",
                icon = Icons.Default.Wallpaper,
                onClick = { onGenerateWallpaperForAesthetic(activeAesthetic) },
                accent = c.secondary,
                modifier = Modifier.weight(1f).testTag("atelier_open_wallpapers_studio")
            )
            OrbitActionButton(
                text = "Posters Studio",
                icon = Icons.Default.Brush,
                onClick = onOpenPostersStudio,
                accent = accent,
                modifier = Modifier.weight(1f).testTag("atelier_open_posters_studio")
            )
        }

        uiState.statusMessage?.let { msg ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = accent, modifier = Modifier.weight(1f))
                    if (uiState.previewPackage != null) {
                        TextButton(onClick = onJumpToHomePreview) {
                            Text("Ver en Home", color = c.primary)
                        }
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.clearMessages() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when (activeTab) {
            0 -> ExploreAestheticsTab(
                activeId = activeAesthetic.id,
                settings = settings,
                onOpenDetail = viewModel::openDetail,
                onPreview = {
                    viewModel.startPreview(it)
                    onJumpToHomePreview()
                },
                onInstall = { pkg ->
                    viewModel.installAesthetic(pkg) { finalized ->
                        onApplyAestheticToSystem?.invoke(finalized)
                    }
                },
                onCustomize = {
                    viewModel.loadIntoCustomizer(it)
                    studioModality = StudioModality.MANUAL
                    selectTab(2)
                },
                onGenerateWallpaper = onGenerateWallpaperForAesthetic,
                onCreatePoster = onCreatePosterForAesthetic,
                modifier = Modifier.weight(1f)
            )
            1 -> ResearchAestheticsTab(
                uiState = uiState,
                onPickImage = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = viewModel::removeReferenceImage,
                onResearch = viewModel::researchAesthetic,
                onChooseGenerationModel = openModelPicker,
                onMaterialize = { dossier ->
                    viewModel.synthesizeAestheticPackage(
                        description = "Materializa '${dossier.topic}': ${dossier.visualCharacteristics}. ${dossier.aiCreativeInterpretation}",
                        blendBaseAestheticA = null,
                        blendBaseAestheticB = null,
                        generateConceptArt = false,
                        useWebTavily = dossier.sources.isEmpty() && SecretsConfig.isTavilyConfigured
                    )
                    studioModality = StudioModality.HYBRID
                    selectTab(2)
                },
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            2 -> AtelierTransformationStudio(
                uiState = uiState,
                selectedModality = studioModality,
                onSelectModality = { studioModality = it },
                onPickImage = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = viewModel::removeReferenceImage,
                onChooseGenerationModel = openModelPicker,
                onSynthesize = { desc, baseA, baseB, genArt, coherence, useTavily ->
                    viewModel.synthesizeAestheticPackage(
                        description = desc,
                        blendBaseAestheticA = baseA,
                        blendBaseAestheticB = baseB,
                        generateConceptArt = genArt,
                        enforceCoherence = coherence,
                        useWebTavily = useTavily
                    )
                },
                onUpdateEditing = viewModel::updateEditingPackage,
                onUndo = viewModel::undoLastChange,
                onApplyCoherence = viewModel::applyCoherenceToEditing,
                onRefineConversation = viewModel::refineByConversation,
                onToggleGlobalPreview = {
                    if (uiState.previewPackage != null) viewModel.exitPreview()
                    else viewModel.startPreview(uiState.editingPackage)
                },
                onJumpToHomePreview = {
                    viewModel.startPreview(uiState.editingPackage)
                    onJumpToHomePreview()
                },
                onGenerateWallpaper = onGenerateWallpaperForAesthetic,
                onCreatePoster = onCreatePosterForAesthetic,
                onSaveDraft = { viewModel.saveCustomAesthetic(it, installImmediately = false) },
                onSaveAndInstall = { pkg ->
                    viewModel.saveCustomAesthetic(pkg, installImmediately = true) { finalized ->
                        onApplyAestheticToSystem?.invoke(finalized)
                    }
                },
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            3 -> MyAtelierTab(
                savedPackages = savedPackages,
                activeId = activeAesthetic.id,
                onPreview = {
                    viewModel.startPreview(it)
                    onJumpToHomePreview()
                },
                onInstall = { pkg ->
                    viewModel.installAesthetic(pkg) { finalized ->
                        onApplyAestheticToSystem?.invoke(finalized)
                    }
                },
                onCustomize = {
                    viewModel.loadIntoCustomizer(it)
                    studioModality = StudioModality.HYBRID
                    selectTab(2)
                },
                onGenerateWallpaper = onGenerateWallpaperForAesthetic,
                onCreatePoster = onCreatePosterForAesthetic,
                onDelete = viewModel::deleteSavedAesthetic,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }
    }

    uiState.selectedDetailPackage?.let { detail ->
        AestheticDossierDialog(
            pkg = detail,
            isActive = detail.id == activeAesthetic.id,
            onPreview = {
                viewModel.closeDetail()
                viewModel.startPreview(detail)
                onJumpToHomePreview()
            },
            onInstall = {
                viewModel.closeDetail()
                viewModel.installAesthetic(detail) { finalized ->
                    onApplyAestheticToSystem?.invoke(finalized)
                }
            },
            onCustomize = {
                viewModel.closeDetail()
                viewModel.loadIntoCustomizer(detail)
                studioModality = StudioModality.MANUAL
                selectTab(2)
            },
            onGenerateWallpaper = {
                viewModel.closeDetail()
                onGenerateWallpaperForAesthetic(detail)
            },
            onCreatePoster = {
                viewModel.closeDetail()
                onCreatePosterForAesthetic(detail)
            },
            onDismiss = viewModel::closeDetail
        )
    }
}

@Composable
private fun ExploreAestheticsTab(
    activeId: String,
    settings: AtelierPillarSettings,
    onOpenDetail: (AestheticPackage) -> Unit,
    onPreview: (AestheticPackage) -> Unit,
    onInstall: (AestheticPackage) -> Unit,
    onCustomize: (AestheticPackage) -> Unit,
    onGenerateWallpaper: (AestheticPackage) -> Unit,
    onCreatePoster: (AestheticPackage) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var selectedFilter by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredPackages = remember(selectedFilter, searchQuery) {
        val base = when (selectedFilter) {
            1 -> AestheticCatalog.builtInPackages.filter { !it.colors.isDark }
            2 -> AestheticCatalog.builtInPackages.filter { it.colors.isDark }
            3 -> AestheticCatalog.builtInPackages.filter {
                it.id in setOf("american_kitsch", "lomo", "vaporwave", "glitter_graphics", "four_colours")
            }
            else -> AestheticCatalog.builtInPackages
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) base else base.filter { pkg ->
            pkg.name.lowercase().contains(q) ||
                pkg.subtitle.lowercase().contains(q) ||
                pkg.era.lowercase().contains(q) ||
                pkg.materials.any { m -> m.lowercase().contains(q) }
        }
    }

    val rows = if (settings.catalogLayout == "COMPACT_GRID") {
        filteredPackages.chunked(2)
    } else {
        filteredPackages.map { listOf(it) }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            OrbitAdaptiveTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Buscar estética, época o material (ej. Aero, 4 Colours, Lomo)...",
                modifier = Modifier.fillMaxWidth().testTag("atelier_explore_search"),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "Todas (${AestheticCatalog.builtInPackages.size})",
                    1 to "Luminosas",
                    2 to "Oscuras / Neón",
                    3 to "Retro / Analógicas"
                ).forEach { (idx, label) ->
                    OrbitFilterChip(
                        selected = selectedFilter == idx,
                        onClick = { selectedFilter = idx },
                        label = label
                    )
                }
            }
        }

        items(rows, key = { it.joinToString("_") { p -> p.id } }) { rowPkgs ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowPkgs.forEach { pkg ->
                    val isActive = pkg.id == activeId
                    val isCompact = settings.catalogLayout == "COMPACT_GRID"
                    val bannerDesign = remember(pkg.id) {
                        AtelierStyleRegistry.buildStarterDesign(pkg, WallpaperAspectPreset.DESKTOP_16_9)
                    }
                    val bannerHeight = when (settings.catalogLayout) {
                        "COMPACT_GRID" -> 112.dp
                        "MAGAZINE" -> 186.dp
                        else -> 154.dp
                    }
                    val cardFont = remember(pkg.typography.displayFont) {
                        pkg.typography.displayFont.toFontFamily()
                    }
                    val heroResId = remember(pkg.heroDrawableKey) {
                        resolveAestheticDrawableRes(pkg.heroDrawableKey)
                    }
                    val previewShape = remember(pkg.id, pkg.frameStyle, pkg.shapes.cardCornerDp, pkg.shapes.cutCorners) {
                        when (pkg.frameStyle) {
                            AestheticFrameStyle.BRUTALIST_INK_BLOCK,
                            AestheticFrameStyle.RETRO_OS_BEVEL,
                            AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
                            else -> pkg.cardShape()
                        }
                    }
                    val bannerHardShadow = pkg.frameStyle.effectiveHardShadowDp(pkg.shapes.hardShadowOffsetDp).coerceAtMost(5)
                    val titleSp = (if (isCompact) 16f else 18.5f) * pkg.typography.displayScaleMultiplier.coerceIn(0.92f, 1.28f)

                    OrbitPanel(
                        accentColor = if (isActive) pkg.colors.primary else pkg.colors.border,
                        onClick = { onOpenDetail(pkg) },
                        contentPadding = PaddingValues(12.dp),
                        frameLabel = pkg.era.take(18),
                        compactFrame = true,
                        modifier = Modifier.weight(1f).testTag("atelier_card_${pkg.id}")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (bannerHardShadow > 0) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .offset(x = bannerHardShadow.dp, y = bannerHardShadow.dp)
                                        .background(pkg.colors.border, previewShape)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(bannerHeight)
                                    .clip(previewShape)
                                    .border(
                                        width = pkg.shapes.borderWidthDp.coerceIn(1.2f, 2.8f).dp,
                                        color = pkg.colors.border.copy(alpha = 0.90f),
                                        shape = previewShape
                                    )
                            ) {
                                if (heroResId != 0) {
                                    Image(
                                        painter = painterResource(heroResId),
                                        contentDescription = pkg.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    WallpaperLiveCanvas(design = bannerDesign, modifier = Modifier.fillMaxSize())
                                }

                                AestheticBannerFrameChromeOverlay(pkg = pkg, modifier = Modifier.fillMaxSize())

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.46f to Color.Transparent,
                                                0.72f to pkg.colors.background.copy(alpha = if (pkg.colors.isDark) 0.56f else 0.45f),
                                                1.0f to pkg.colors.background.copy(alpha = 0.92f)
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .fillMaxWidth()
                                        .padding(
                                            start = 8.dp,
                                            end = 8.dp,
                                            top = if (pkg.frameStyle == AestheticFrameStyle.RETRO_OS_BEVEL) 20.dp else 8.dp
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (settings.showHistorySources) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(pkg.colors.background.copy(alpha = 0.88f))
                                                .border(1.dp, pkg.colors.border.copy(alpha = 0.78f), RoundedCornerShape(999.dp))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(pkg.era.uppercase(), style = MaterialTheme.typography.labelSmall, color = pkg.colors.primary, maxLines = 1)
                                        }
                                    } else Spacer(Modifier.width(1.dp))

                                    if (isActive) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(pkg.colors.primary)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text("ACTIVA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = pkg.colors.onPrimary)
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(
                                            start = 10.dp,
                                            end = 10.dp,
                                            bottom = if (pkg.frameStyle == AestheticFrameStyle.LOMO_FILM_STRIP || pkg.frameStyle == AestheticFrameStyle.KITSCH_DINER_CHROME) 12.dp else 9.dp
                                        )
                                ) {
                                    Text(
                                        text = if (pkg.typography.uppercaseHeaders) pkg.name.uppercase() else pkg.name,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = cardFont,
                                            fontSize = titleSp.sp,
                                            lineHeight = (titleSp * 1.18f).sp,
                                            fontWeight = FontWeight(pkg.typography.displayWeight.coerceIn(400, 900)),
                                            letterSpacing = pkg.typography.displayLetterSpacingSp.sp
                                        ),
                                        color = pkg.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!isCompact) {
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            listOf(pkg.colors.background, pkg.colors.surfaceElevated, pkg.colors.primary, pkg.colors.secondary, pkg.colors.tertiary).forEach { sw ->
                                                Box(Modifier.size(13.dp).clip(CircleShape).background(sw).border(1.dp, pkg.colors.textPrimary.copy(alpha = 0.55f), CircleShape))
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${pkg.frameStyle.label} · ${pkg.surfaceTreatment.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = pkg.colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(pkg.subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = if (isCompact) 2 else 3, overflow = TextOverflow.Ellipsis)

                        if (settings.showQuickTools) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OrbitActionButton(
                                    text = if (isCompact) "Ver" else "Preview",
                                    icon = Icons.Default.Visibility,
                                    onClick = { onPreview(pkg) },
                                    accent = pkg.colors.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                OrbitActionButton(
                                    text = if (isActive) "Activa" else "Instalar",
                                    icon = Icons.Default.Check,
                                    enabled = !isActive,
                                    onClick = { onInstall(pkg) },
                                    accent = pkg.colors.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (!isCompact) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OrbitActionButton(
                                        text = "Editar",
                                        icon = Icons.Default.Tune,
                                        onClick = { onCustomize(pkg) },
                                        accent = pkg.colors.secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OrbitActionButton(
                                        text = "Fondo",
                                        icon = Icons.Default.Wallpaper,
                                        onClick = { onGenerateWallpaper(pkg) },
                                        accent = pkg.colors.tertiary,
                                        modifier = Modifier.weight(1f).testTag("atelier_wallpaper_${pkg.id}")
                                    )
                                    OrbitActionButton(
                                        text = "Póster",
                                        icon = Icons.Default.Brush,
                                        onClick = { onCreatePoster(pkg) },
                                        accent = pkg.colors.primary,
                                        modifier = Modifier.weight(1f).testTag("atelier_poster_${pkg.id}")
                                    )
                                }
                            }
                        }
                    }
                }
                if (settings.catalogLayout == "COMPACT_GRID" && rowPkgs.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun AtelierModelPickerButton(uiState: AtelierUiState, onClick: () -> Unit, accent: Color) {
    val model = uiState.selectedGenerationModel
    val colors = LocalOrbitAesthetic.current.colors
    OrbitActionButton(
        text = "Elegir modelo de Atelier",
        icon = Icons.Default.Search,
        enabled = !uiState.isResearching && !uiState.isSynthesizing,
        onClick = onClick,
        accent = accent,
        modifier = Modifier.fillMaxWidth().testTag("atelier_model_picker")
    )
    if (model != null) {
        Spacer(Modifier.height(4.dp))
        val provider = if (model.provider == "openrouter") "OpenRouter" else "Gemini"
        Text(
            text = "${model.name} · $provider\n${model.id}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun ResearchAestheticsTab(
    uiState: AtelierUiState,
    onPickImage: () -> Unit,
    onRemoveImage: (Int) -> Unit,
    onResearch: (String, Boolean) -> Unit,
    onChooseGenerationModel: () -> Unit,
    onMaterialize: (AestheticResearchDossier) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    val uriHandler = LocalUriHandler.current
    val integrationStatus by SecretsConfig.statusFlow.collectAsStateWithLifecycle()
    var topic by rememberSaveable { mutableStateOf("") }
    var useTavily by rememberSaveable(integrationStatus.tavilyConfigured) { mutableStateOf(integrationStatus.tavilyConfigured) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OrbitPanel(accentColor = accent) {
                Text("Investigación de Estéticas (Aesthetics Wiki + IA)", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Estudia orígenes históricos, materiales, subestilos y adjunta imágenes visuales de referencia para fundamentar un nuevo paquete.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                AtelierModelPickerButton(uiState, onChooseGenerationModel, accent)
                Spacer(Modifier.height(8.dp))
                OrbitAdaptiveTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    placeholder = "Ej: Frutiger Metro, Solarpunk, Cassette Futurism...",
                    modifier = Modifier.fillMaxWidth().testTag("atelier_research_input"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Checkbox(
                            checked = useTavily && integrationStatus.tavilyConfigured,
                            onCheckedChange = { useTavily = it },
                            enabled = integrationStatus.tavilyConfigured
                        )
                        Text(
                            text = if (integrationStatus.tavilyConfigured) {
                                "Buscar en Tavily Web"
                            } else {
                                "Tavily Web (sin clave en Llaves)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (integrationStatus.tavilyConfigured) c.textPrimary else c.textSecondary
                        )
                    }
                    TextButton(onClick = onPickImage) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Adjuntar referencia", tint = accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Referencia", color = accent)
                    }
                }
                if (uiState.referenceImages.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        uiState.referenceImages.forEachIndexed { idx, bmp ->
                            Box(modifier = Modifier.size(64.dp)) {
                                Image(bmp.asImageBitmap(), "Referencia visual", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(LocalOrbitAesthetic.current.chipShape()).border(1.dp, accent, LocalOrbitAesthetic.current.chipShape()))
                                IconButton(onClick = { onRemoveImage(idx) }, modifier = Modifier.align(Alignment.TopEnd).size(22.dp).background(c.background.copy(alpha = 0.7f))) {
                                    Icon(Icons.Default.Close, contentDescription = "Quitar", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
                OrbitActionButton(
                    text = if (uiState.isResearching) "Investigando fuentes..." else "Investigar estética",
                    icon = Icons.Default.Search,
                    enabled = topic.isNotBlank() && uiState.selectedGenerationModel != null &&
                        !uiState.isResearching && !uiState.isSynthesizing,
                    onClick = { onResearch(topic, useTavily) },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth().testTag("atelier_research_submit")
                )
            }
        }

        uiState.researchDossier?.let { dossier ->
            item {
                OrbitPanel(accentColor = accent) {
                    Text(dossier.topic, style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                    Text(dossier.era.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent)
                    Spacer(Modifier.height(8.dp))
                    Text("ORÍGENES DOCUMENTADOS", style = MaterialTheme.typography.labelSmall, color = c.primary)
                    Text(dossier.documentedOrigins, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text("CARACTERÍSTICAS Y FILOSOFÍA", style = MaterialTheme.typography.labelSmall, color = c.primary)
                    Text("${dossier.visualCharacteristics}\n\n${dossier.designPhilosophy}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    if (dossier.materials.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Materiales: ${dossier.materials.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = c.secondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("INTERPRETACIÓN CREATIVA IA (PARA ORBIT)", style = MaterialTheme.typography.labelSmall, color = accent)
                    Text(dossier.aiCreativeInterpretation, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)

                    if (dossier.sources.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("FUENTES VERIFICADAS", style = MaterialTheme.typography.labelSmall, color = c.primary)
                        dossier.sources.take(5).forEach { s ->
                            Text(
                                text = "• ${s.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    if (s.url.startsWith("http")) runCatching { uriHandler.openUri(s.url) }
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OrbitActionButton(
                        text = "Materializar en Estudio 10D",
                        icon = Icons.Default.AutoAwesome,
                        onClick = { onMaterialize(dossier) },
                        enabled = uiState.selectedGenerationModel != null && !uiState.isResearching && !uiState.isSynthesizing,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MyAtelierTab(
    savedPackages: List<AestheticPackage>,
    activeId: String,
    onPreview: (AestheticPackage) -> Unit,
    onInstall: (AestheticPackage) -> Unit,
    onCustomize: (AestheticPackage) -> Unit,
    onGenerateWallpaper: (AestheticPackage) -> Unit,
    onCreatePoster: (AestheticPackage) -> Unit,
    onDelete: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(savedPackages, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) savedPackages else savedPackages.filter {
            it.name.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        if (savedPackages.isNotEmpty()) {
            item {
                OrbitAdaptiveTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Buscar en tus estéticas guardadas...",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                OrbitPanel(accentColor = accent) {
                    Text(
                        text = if (savedPackages.isEmpty()) "Aún no tienes estéticas personalizadas guardadas." else "No hay coincidencias para \"$query\".",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Crea o edita una en Estudio 10D (Automática, Manual o Híbrida). Se guardan en tu dispositivo automáticamente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
            }
        }
        items(filtered, key = { it.id }) { pkg ->
            val isActive = pkg.id == activeId
            val bannerDesign = remember(pkg.id, pkg.colors.primaryHex, pkg.colors.backgroundHex) {
                AtelierStyleRegistry.buildStarterDesign(pkg, WallpaperAspectPreset.DESKTOP_16_9)
            }
            val heroResId = remember(pkg.heroDrawableKey) {
                resolveAestheticDrawableRes(pkg.heroDrawableKey)
            }
            val cardFont = remember(pkg.typography.displayFont) { pkg.typography.displayFont.toFontFamily() }
            val previewShape = remember(pkg.id, pkg.frameStyle, pkg.shapes.cardCornerDp, pkg.shapes.cutCorners) {
                when (pkg.frameStyle) {
                    AestheticFrameStyle.BRUTALIST_INK_BLOCK,
                    AestheticFrameStyle.RETRO_OS_BEVEL,
                    AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
                    else -> pkg.cardShape()
                }
            }
            val bannerHardShadow = pkg.frameStyle.effectiveHardShadowDp(pkg.shapes.hardShadowOffsetDp).coerceAtMost(5)
            val titleSp = 18.5f * pkg.typography.displayScaleMultiplier.coerceIn(0.92f, 1.28f)

            OrbitPanel(
                accentColor = if (isActive) pkg.colors.primary else pkg.colors.border,
                contentPadding = PaddingValues(12.dp),
                frameLabel = pkg.era.take(18),
                compactFrame = true
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (bannerHardShadow > 0) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(x = bannerHardShadow.dp, y = bannerHardShadow.dp)
                                .background(pkg.colors.border, previewShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .clip(previewShape)
                            .border(pkg.shapes.borderWidthDp.coerceIn(1.2f, 2.8f).dp, pkg.colors.border.copy(alpha = 0.90f), previewShape)
                    ) {
                        if (pkg.customWallpaperUri.isNotBlank()) {
                            AsyncImage(
                                model = Uri.parse(pkg.customWallpaperUri),
                                contentDescription = pkg.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (heroResId != 0) {
                            Image(
                                painter = painterResource(heroResId),
                                contentDescription = pkg.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            WallpaperLiveCanvas(design = bannerDesign, modifier = Modifier.fillMaxSize())
                        }
                        AestheticBannerFrameChromeOverlay(pkg = pkg, modifier = Modifier.fillMaxSize())
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.5f to pkg.colors.background.copy(alpha = 0.45f),
                                        1.0f to pkg.colors.background.copy(alpha = 0.90f)
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(
                                    end = 6.dp,
                                    top = if (pkg.frameStyle == AestheticFrameStyle.RETRO_OS_BEVEL) 18.dp else 4.dp
                                ),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(pkg.colors.primary)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("ACTIVA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = pkg.colors.onPrimary)
                                }
                            }
                            IconButton(
                                onClick = { onDelete(pkg.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(pkg.colors.background.copy(alpha = 0.78f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar estética", tint = pkg.colors.textPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(
                                    start = 10.dp,
                                    end = 10.dp,
                                    bottom = if (pkg.frameStyle == AestheticFrameStyle.LOMO_FILM_STRIP || pkg.frameStyle == AestheticFrameStyle.KITSCH_DINER_CHROME) 12.dp else 10.dp
                                )
                        ) {
                            Text(
                                text = if (pkg.typography.uppercaseHeaders) pkg.name.uppercase() else pkg.name,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = cardFont,
                                    fontSize = titleSp.sp,
                                    lineHeight = (titleSp * 1.18f).sp,
                                    fontWeight = FontWeight(pkg.typography.displayWeight.coerceIn(400, 900)),
                                    letterSpacing = pkg.typography.displayLetterSpacingSp.sp
                                ),
                                color = pkg.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                listOf(pkg.colors.background, pkg.colors.surfaceElevated, pkg.colors.primary, pkg.colors.secondary, pkg.colors.tertiary).forEach { sw ->
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(sw).border(1.dp, pkg.colors.textPrimary.copy(alpha = 0.5f), CircleShape))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("${pkg.frameStyle.label} · ${pkg.surfaceTreatment.label}", style = MaterialTheme.typography.labelSmall, color = pkg.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (pkg.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(pkg.subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitActionButton(text = "Preview", icon = Icons.Default.Visibility, onClick = { onPreview(pkg) }, accent = pkg.colors.secondary, modifier = Modifier.weight(1f))
                    OrbitActionButton(
                        text = if (isActive) "Activa" else "Instalar",
                        icon = Icons.Default.Check,
                        enabled = !isActive,
                        onClick = { onInstall(pkg) },
                        accent = pkg.colors.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrbitActionButton(text = "Editar", icon = Icons.Default.Tune, onClick = { onCustomize(pkg) }, accent = c.secondary, modifier = Modifier.weight(1f))
                    OrbitActionButton(text = "Fondo", icon = Icons.Default.Wallpaper, onClick = { onGenerateWallpaper(pkg) }, accent = pkg.colors.tertiary, modifier = Modifier.weight(1f))
                    OrbitActionButton(text = "Póster", icon = Icons.Default.Brush, onClick = { onCreatePoster(pkg) }, accent = pkg.colors.primary, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AestheticDossierDialog(
    pkg: AestheticPackage,
    isActive: Boolean,
    onPreview: () -> Unit,
    onInstall: () -> Unit,
    onCustomize: () -> Unit,
    onGenerateWallpaper: () -> Unit,
    onCreatePoster: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceOpaque,
        title = {
            Column {
                Text(pkg.era.uppercase(), style = MaterialTheme.typography.labelSmall, color = pkg.colors.primary)
                Text(pkg.name, style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
            }
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                item { Text(pkg.subtitle, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary) }
                item {
                    Text("CONTEXTO HISTÓRICO Y ORÍGENES", style = MaterialTheme.typography.labelSmall, color = pkg.colors.primary)
                    Text(pkg.originSummary, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                if (pkg.culturalAssociations.isNotBlank()) {
                    item {
                        Text("ASOCIACIONES CULTURALES", style = MaterialTheme.typography.labelSmall, color = pkg.colors.primary)
                        Text(pkg.culturalAssociations, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                }
                item {
                    Text("FILOSOFÍA Y MATERIALES", style = MaterialTheme.typography.labelSmall, color = pkg.colors.primary)
                    Text("${pkg.visualPhilosophy}\nMateriales: ${pkg.materials.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                if (pkg.principles.isNotEmpty()) {
                    item {
                        Text("PRINCIPIOS EN ORBIT", style = MaterialTheme.typography.labelSmall, color = pkg.colors.primary)
                        pkg.principles.forEach { p -> Text("• $p", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary) }
                    }
                }
                item { Text("Atribución: ${pkg.sourceAttribution}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCreatePoster) { Text("Póster", color = pkg.colors.secondary) }
                TextButton(onClick = onGenerateWallpaper) { Text("Fondo", color = pkg.colors.tertiary) }
                TextButton(onClick = onCustomize) { Text("Editar", color = c.secondary) }
                TextButton(onClick = onPreview) { Text("Preview", color = c.primary) }
                if (!isActive) TextButton(onClick = onInstall) { Text("Instalar", color = pkg.colors.primary) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = c.textSecondary) }
        }
    )
}

@Composable
private fun AestheticBannerFrameChromeOverlay(
    pkg: AestheticPackage,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (pkg.frameStyle) {
            AestheticFrameStyle.AERO_AQUA_GLASS -> {
                val dome = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.38f)
                    quadraticTo(w * 0.5f, h * 0.52f, 0f, h * 0.34f)
                    close()
                }
                drawPath(dome, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.44f), Color.Transparent)))
                drawLine(Color.White.copy(alpha = 0.85f), Offset(0f, 1.5.dp.toPx()), Offset(w, 1.5.dp.toPx()), 2.dp.toPx())
                drawCircle(
                    color = Color.White.copy(alpha = 0.52f),
                    radius = 12.dp.toPx(),
                    center = Offset(w * 0.88f, h * 0.24f),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
            AestheticFrameStyle.METRO_VECTOR_POP -> {
                val sweep = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.62f, 0f)
                    quadraticTo(w * 0.40f, h * 0.32f, 0f, h * 0.46f)
                    close()
                }
                drawPath(
                    sweep,
                    Brush.horizontalGradient(listOf(Color(0xFFFFC700).copy(alpha = 0.34f), pkg.colors.secondary.copy(alpha = 0.28f), Color.Transparent))
                )
                listOf(pkg.colors.secondary, Color(0xFFFFC700), pkg.colors.primary).forEachIndexed { idx, col ->
                    drawCircle(
                        color = col.copy(alpha = 0.68f),
                        radius = (14f - idx * 4f).dp.toPx() * 0.7f,
                        center = Offset(w * 0.90f, h * 0.22f),
                        style = Stroke(width = 2.2f)
                    )
                }
            }
            AestheticFrameStyle.KITSCH_DINER_CHROME -> {
                val cell = 9.dp.toPx()
                val stripH = 6.dp.toPx()
                var cx = 0f
                var odd = false
                while (cx < w) {
                    drawRect(
                        color = if (odd) pkg.colors.border else Color.White,
                        topLeft = Offset(cx, h - stripH),
                        size = Size(cell, stripH)
                    )
                    cx += cell
                    odd = !odd
                }
            }
            AestheticFrameStyle.GLITTER_Y2K_BLING -> {
                listOf(
                    Triple(w * 0.88f, h * 0.22f, 10.dp.toPx()),
                    Triple(w * 0.78f, h * 0.34f, 6.dp.toPx()),
                    Triple(w * 0.14f, h * 0.52f, 8.dp.toPx())
                ).forEachIndexed { idx, (sx, sy, r) ->
                    val col = if (idx % 2 == 0) Color.White else pkg.colors.secondary
                    drawFourPointStar(Offset(sx, sy), r, col.copy(alpha = 0.90f))
                }
            }
            AestheticFrameStyle.LOMO_FILM_STRIP -> {
                val barH = 10.dp.toPx()
                drawRect(Color(0xFF0A0908).copy(alpha = 0.88f), Offset.Zero, Size(w, barH))
                drawRect(Color(0xFF0A0908).copy(alpha = 0.88f), Offset(0f, h - barH), Size(w, barH))
                var fx = 6.dp.toPx()
                while (fx < w - 6.dp.toPx()) {
                    drawRect(Color(0xFFFBF5EA).copy(alpha = 0.75f), Offset(fx, 2.5.dp.toPx()), Size(6.dp.toPx(), 4.5.dp.toPx()))
                    drawRect(Color(0xFFFBF5EA).copy(alpha = 0.75f), Offset(fx, h - barH + 2.5.dp.toPx()), Size(6.dp.toPx(), 4.5.dp.toPx()))
                    fx += 14.dp.toPx()
                }
            }
            AestheticFrameStyle.RETRO_OS_BEVEL -> {
                val barH = 15.dp.toPx()
                drawRect(
                    brush = Brush.horizontalGradient(listOf(pkg.colors.primary.copy(alpha = 0.90f), pkg.colors.secondary.copy(alpha = 0.82f))),
                    topLeft = Offset.Zero,
                    size = Size(w, barH)
                )
                val btn = 9.dp.toPx()
                listOf(0, 1, 2).forEach { idx ->
                    val bx = w - 4.dp.toPx() - (3 - idx) * (btn + 2.dp.toPx())
                    drawRect(Color(0xFFD9D6CE), Offset(bx, 3.dp.toPx()), Size(btn, btn))
                }
                var sy = barH + 4.dp.toPx()
                while (sy < h) {
                    drawLine(Color.Black.copy(alpha = 0.14f), Offset(0f, sy), Offset(w, sy), 1f)
                    sy += 4.dp.toPx()
                }
            }
            AestheticFrameStyle.BRUTALIST_INK_BLOCK -> {
                val tick = 9.dp.toPx()
                drawLine(pkg.colors.primary, Offset(0f, tick), Offset(tick, 0f), 2.5.dp.toPx())
                drawRect(pkg.colors.primary, Offset(w - 8.dp.toPx(), h - 8.dp.toPx()), Size(8.dp.toPx(), 8.dp.toPx()))
            }
            AestheticFrameStyle.CLEAN -> Unit
        }
    }
}
