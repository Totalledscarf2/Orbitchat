package com.example.posters

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.AestheticCatalog
import com.example.atelier.AestheticPackage
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.cardShape
import com.example.atelier.parseHexColor
import com.example.atelier.toFontFamily

@Composable
fun PostersStudioScreen(
    viewModel: PostersViewModel,
    availableCustomAesthetics: List<AestheticPackage>,
    onBackToAtelier: () -> Unit,
    onSwitchToWallpapersStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.atelier

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()

    val allAesthetics = remember(availableCustomAesthetics) {
        (availableCustomAesthetics + AestheticCatalog.builtInPackages).distinctBy { it.id }
    }

    if (uiState.activeSection != PosterStudioSection.HUB) {
        BackHandler {
            viewModel.selectSection(PosterStudioSection.HUB)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OrbitDepartmentHeader(
            title = "Posters Studio",
            subtitle = "Estudio de Diseño Gráfico IA · Dirección de Arte & ADN Atelier",
            accent = accent,
            badge = when (uiState.activeSection) {
                PosterStudioSection.HUB -> "${projects.size} PROYECTOS · ${collections.size} COLECCIONES"
                PosterStudioSection.BRIEF -> "${uiState.currentBrief.creativeMode.label.uppercase()} · ${uiState.currentBrief.format.shortBadge}"
                PosterStudioSection.EDITOR -> {
                    val ver = uiState.workingRevision?.versionNumber ?: 1
                    "REVISIÓN V$ver · ${uiState.workingRevision?.brief?.format?.shortBadge ?: "2:3"}"
                }
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSwitchToWallpapersStudio,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("posters_switch_wallpapers")
                    ) {
                        Icon(
                            Icons.Default.Wallpaper,
                            contentDescription = "Ir a Wallpapers Studio",
                            tint = c.secondary
                        )
                    }
                    IconButton(
                        onClick = onBackToAtelier,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("posters_back_atelier")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a Atelier",
                            tint = accent
                        )
                    }
                }
            }
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrbitFilterChip(
                selected = uiState.activeSection == PosterStudioSection.HUB,
                onClick = { viewModel.selectSection(PosterStudioSection.HUB) },
                label = "Estudio",
                accent = accent
            )
            OrbitFilterChip(
                selected = uiState.activeSection == PosterStudioSection.BRIEF,
                onClick = { viewModel.selectSection(PosterStudioSection.BRIEF) },
                label = "Brief & ADN",
                accent = accent
            )
            if (uiState.editingProject != null) {
                OrbitFilterChip(
                    selected = uiState.activeSection == PosterStudioSection.EDITOR,
                    onClick = { viewModel.selectSection(PosterStudioSection.EDITOR) },
                    label = "Mesa de Edición",
                    accent = accent
                )
            }
            OrbitFilterChip(
                selected = false,
                onClick = onSwitchToWallpapersStudio,
                label = "Wallpapers Studio",
                accent = c.secondary
            )
        }

        if (uiState.isLoading) {
            Spacer(Modifier.height(8.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(12.dp)) {
                Text(
                    uiState.loadingPhaseLabel.ifBlank { "Procesando diseño con IA..." },
                    style = MaterialTheme.typography.labelLarge,
                    color = accent
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.2f)
                )
            }
        }

        uiState.statusMessage?.let { msg ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = accent, contentPadding = PaddingValues(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = viewModel::clearMessages) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar aviso", tint = accent)
                    }
                }
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = viewModel::clearMessages) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar error", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        when (uiState.activeSection) {
            PosterStudioSection.HUB -> PosterStudioHubTab(
                projects = projects,
                collections = collections,
                allAesthetics = allAesthetics,
                accent = accent,
                onCreateNew = { viewModel.startNewPosterWithAesthetic(null) },
                onStartWithAesthetic = { viewModel.startNewPosterWithAesthetic(it) },
                onLoadTemplate = { viewModel.loadTemplateIntoBrief(it) },
                onOpenProject = { viewModel.openProject(it) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onDuplicateProject = { viewModel.duplicateProject(it) },
                onDeleteProject = { viewModel.deleteProject(it.id) },
                onAssignCollection = { proj, colId -> viewModel.assignProjectCollection(proj, colId) },
                onCreateCollection = { n, d, hex -> viewModel.createCollection(n, d, hex) },
                onDeleteCollection = { viewModel.deleteCollection(it) },
                modifier = Modifier.weight(1f)
            )

            PosterStudioSection.BRIEF -> PosterBriefComposerTab(
                brief = uiState.currentBrief,
                allAesthetics = allAesthetics,
                isLoading = uiState.isLoading,
                accent = accent,
                onUpdateBrief = viewModel::updateBrief,
                onToggleAesthetic = viewModel::toggleAestheticInFusion,
                onUpdateWeight = viewModel::updateAestheticWeight,
                onParseFreeform = { text -> viewModel.parseFreeformIdea(text, allAesthetics) },
                onGenerate = { viewModel.generatePosterFromBrief(allAesthetics) },
                loadModels = viewModel::loadPosterModels,
                modifier = Modifier.weight(1f)
            )

            PosterStudioSection.EDITOR -> PosterEditorWorkspaceTab(
                uiState = uiState,
                collections = collections,
                allAesthetics = allAesthetics,
                accent = accent,
                onSelectLayer = viewModel::selectLayer,
                onDragLayer = { layerId, dx, dy ->
                    viewModel.updateWorkingOverlayLayer(layerId) { layer ->
                        layer.copy(
                            xFraction = (layer.xFraction + dx).coerceIn(0f, 0.92f),
                            yFraction = (layer.yFraction + dy).coerceIn(0f, 0.94f)
                        )
                    }
                },
                onUpdateLayer = viewModel::updateWorkingOverlayLayer,
                onAddLayer = viewModel::addOverlayLayer,
                onRemoveLayer = viewModel::removeOverlayLayer,
                onReorderLayer = viewModel::reorderLayerPriority,
                onUpdateFilter = viewModel::updateBackgroundFilter,
                onSwitchTextStrategy = { strategy -> viewModel.switchTextStrategyInEditor(strategy, allAesthetics) },
                onUpdateFormat = viewModel::updateFormatInEditor,
                onCommitSnapshot = viewModel::commitManualRevision,
                onApplyNaturalEdit = { prompt -> viewModel.applyNaturalLanguageModification(prompt, allAesthetics) },
                onGenerateVariation = { editPrompt, varHint, keepRef ->
                    viewModel.generateVariationOrVisualEdit(editPrompt, varHint, keepRef, allAesthetics)
                },
                onRestoreRevision = viewModel::restoreRevision,
                onToggleFavorite = { uiState.editingProject?.let(viewModel::toggleFavorite) },
                onDuplicate = { uiState.editingProject?.let(viewModel::duplicateProject) },
                onAssignCollection = { colId ->
                    uiState.editingProject?.let { viewModel.assignProjectCollection(it, colId) }
                },
                onExportToGallery = viewModel::exportCurrentPosterToGallery,
                onSharePoster = viewModel::shareCurrentPoster,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PosterStudioHubTab(
    projects: List<PosterProject>,
    collections: List<PosterCollection>,
    allAesthetics: List<AestheticPackage>,
    accent: Color,
    onCreateNew: () -> Unit,
    onStartWithAesthetic: (AestheticPackage) -> Unit,
    onLoadTemplate: (PosterTemplate) -> Unit,
    onOpenProject: (PosterProject) -> Unit,
    onToggleFavorite: (PosterProject) -> Unit,
    onDuplicateProject: (PosterProject) -> Unit,
    onDeleteProject: (PosterProject) -> Unit,
    onAssignCollection: (PosterProject, String) -> Unit,
    onCreateCollection: (String, String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalOrbitAesthetic.current.colors
    var selectedModeFilter by rememberSaveable { mutableStateOf<PosterCreativeMode?>(null) }
    var selectedCollectionFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, FAVORITES, or collectionId
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var collectionAssignTarget by remember { mutableStateOf<PosterProject?>(null) }

    val favoriteProjects = remember(projects) { projects.filter { it.favorite } }
    val filteredSavedProjects = remember(projects, selectedCollectionFilter) {
        when (selectedCollectionFilter) {
            "ALL" -> projects
            "FAVORITES" -> projects.filter { it.favorite }
            else -> projects.filter { it.collectionId == selectedCollectionFilter }
        }
    }
    val filteredTemplates = remember(selectedModeFilter) {
        val m = selectedModeFilter
        if (m == null) PosterTemplatesCatalog.templates
        else PosterTemplatesCatalog.templates.filter { it.brief.creativeMode == m }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // 1. Hero Studio Banner + Create New Poster CTA
        item {
            OrbitPanel(
                accentColor = accent,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Mesa de Dirección de Arte",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Crea afiches culturales, editoriales, publicitarios y experimentales conectados directamente al ADN real de Atelier.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(accent, c.primary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Estudio IA Posters",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                OrbitActionButton(
                    text = "Crear Nuevo Póster",
                    onClick = onCreateNew,
                    icon = Icons.Default.Add,
                    accent = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("posters_create_new_button")
                )
            }
        }

        // 2. Recent Projects Carousel
        if (projects.isNotEmpty()) {
            item {
                Text(
                    "Proyectos Recientes",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(projects.take(8), key = { "recent_${it.id}" }) { proj ->
                        PosterProjectMiniCard(
                            project = proj,
                            onClick = { onOpenProject(proj) },
                            onToggleFavorite = { onToggleFavorite(proj) }
                        )
                    }
                }
            }
        }

        // 3. Inspiration Templates & Creative Modes
        item {
            Text(
                "Plantillas e Inspiración",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrbitFilterChip(
                    selected = selectedModeFilter == null,
                    onClick = { selectedModeFilter = null },
                    label = "Todos los modos",
                    accent = accent
                )
                PosterCreativeMode.entries.forEach { mode ->
                    OrbitFilterChip(
                        selected = selectedModeFilter == mode,
                        onClick = { selectedModeFilter = mode },
                        label = mode.label,
                        accent = accent
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredTemplates, key = { it.id }) { tpl ->
                    val pkg = allAesthetics.firstOrNull { it.id == tpl.brief.aestheticBindings.firstOrNull()?.aestheticId }
                        ?: AestheticCatalog.frutigerMetro
                    val pColor = parseHexColor(pkg.colors.primaryHex, accent)
                    val bgColor = parseHexColor(pkg.colors.backgroundHex, c.surface)
                    OrbitPanel(
                        accentColor = pColor,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .width(230.dp)
                            .clickable { onLoadTemplate(tpl) }
                            .testTag("poster_template_${tpl.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(bgColor, pColor)))
                                .padding(10.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                tpl.brief.mainTitle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = pkg.typography.displayFont.toFontFamily()
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(tpl.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text(tpl.categoryTag, style = MaterialTheme.typography.labelSmall, color = pColor)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tpl.previewSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Graphic Styles Explorer (Atelier DNA integration)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Explorar Estilos Gráficos (Atelier)",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Text(
                        "Toca cualquier estética para iniciar un cartel con su ADN real",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                Icon(Icons.Default.Palette, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(allAesthetics, key = { "style_${it.id}" }) { pkg ->
                    val primaryC = parseHexColor(pkg.colors.primaryHex, accent)
                    val secC = parseHexColor(pkg.colors.secondaryHex, c.secondary)
                    val bgC = parseHexColor(pkg.colors.backgroundHex, c.surface)
                    OrbitPanel(
                        accentColor = primaryC,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .width(195.dp)
                            .clickable { onStartWithAesthetic(pkg) }
                            .testTag("poster_style_explorer_${pkg.id}")
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(bgC, primaryC, secC).forEach { swatch ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(1.dp, c.border.copy(alpha = 0.4f), CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            pkg.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = pkg.typography.displayFont.toFontFamily()
                            ),
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            pkg.surfaceTreatment.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryC
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            pkg.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 5. Favorites Collection Quick Shelf
        if (favoriteProjects.isNotEmpty()) {
            item {
                Text(
                    "Colección de Favoritos (${favoriteProjects.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favoriteProjects, key = { "fav_${it.id}" }) { proj ->
                        PosterProjectMiniCard(
                            project = proj,
                            onClick = { onOpenProject(proj) },
                            onToggleFavorite = { onToggleFavorite(proj) }
                        )
                    }
                }
            }
        }

        // 6. Collections & Saved Projects Access
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Proyectos Guardados y Colecciones",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                TextButton(
                    onClick = { showCreateCollectionDialog = true },
                    modifier = Modifier.testTag("posters_new_collection_btn")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nueva colección")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrbitFilterChip(
                    selected = selectedCollectionFilter == "ALL",
                    onClick = { selectedCollectionFilter = "ALL" },
                    label = "Todos (${projects.size})",
                    accent = accent
                )
                OrbitFilterChip(
                    selected = selectedCollectionFilter == "FAVORITES",
                    onClick = { selectedCollectionFilter = "FAVORITES" },
                    label = "Favoritos (${favoriteProjects.size})",
                    accent = accent
                )
                collections.forEach { col ->
                    OrbitFilterChip(
                        selected = selectedCollectionFilter == col.id,
                        onClick = { selectedCollectionFilter = col.id },
                        label = col.name,
                        accent = parseHexColor(col.accentHex, accent)
                    )
                }
            }
        }

        if (filteredSavedProjects.isEmpty()) {
            item {
                OrbitPanel(contentPadding = PaddingValues(18.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = c.textSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (projects.isEmpty()) "Aún no tienes pósteres guardados" else "No hay pósteres en esta vista",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                        Text(
                            "Crea tu primer cartel con dirección de arte IA o selecciona una plantilla inspiracional arriba.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredSavedProjects, key = { "saved_${it.id}" }) { proj ->
                val activeRev = proj.activeRevision
                val colName = collections.firstOrNull { it.id == proj.collectionId }?.name
                OrbitPanel(
                    accentColor = if (proj.favorite) c.secondary else accent,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenProject(proj) }
                        .testTag("poster_project_card_${proj.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PosterThumbnailPreview(
                            fileName = activeRev?.artworkFileName.orEmpty(),
                            fallbackColors = activeRev?.artDirection?.suggestedPaletteHex.orEmpty(),
                            modifier = Modifier
                                .size(width = 62.dp, height = 84.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                proj.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                buildString {
                                    append(activeRev?.brief?.creativeMode?.label ?: "Póster")
                                    append(" · v${activeRev?.versionNumber ?: 1} (${proj.revisions.size} rev.)")
                                    if (!colName.isNullOrBlank()) append(" · $colName")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                activeRev?.brief?.aestheticBindings?.joinToString(" + ") { it.aestheticName }.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(proj) }) {
                            Icon(
                                if (proj.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorito",
                                tint = if (proj.favorite) c.secondary else c.textSecondary
                            )
                        }
                        IconButton(onClick = { collectionAssignTarget = proj }) {
                            Icon(Icons.Default.Bookmark, contentDescription = "Mover a colección", tint = c.textSecondary)
                        }
                        IconButton(onClick = { onDuplicateProject(proj) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicar proyecto", tint = c.textSecondary)
                        }
                        IconButton(onClick = { onDeleteProject(proj) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar proyecto", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (collections.isNotEmpty()) {
            item {
                Text("Administrar Colecciones", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    collections.forEach { col ->
                        OrbitPanel(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(col.name, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                                IconButton(
                                    onClick = { onDeleteCollection(col.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Eliminar colección", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCollectionDialog) {
        var colName by remember { mutableStateOf("") }
        var colDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCollectionDialog = false },
            title = { Text("Nueva Colección de Pósteres") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = colName,
                        onValueChange = { colName = it },
                        label = { Text("Nombre (ej. Conciertos 2026)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = colDesc,
                        onValueChange = { colDesc = it },
                        label = { Text("Descripción breve (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (colName.isNotBlank()) {
                            onCreateCollection(colName, colDesc, "#0084E8")
                            showCreateCollectionDialog = false
                        }
                    }
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCollectionDialog = false }) { Text("Cancelar") }
            }
        )
    }

    collectionAssignTarget?.let { targetProj ->
        AlertDialog(
            onDismissRequest = { collectionAssignTarget = null },
            title = { Text("Organizar '${targetProj.title}'") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            onAssignCollection(targetProj, "")
                            collectionAssignTarget = null
                        }
                    ) { Text("Sin colección") }
                    collections.forEach { col ->
                        TextButton(
                            onClick = {
                                onAssignCollection(targetProj, col.id)
                                collectionAssignTarget = null
                            }
                        ) { Text(col.name) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { collectionAssignTarget = null }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun PosterProjectMiniCard(
    project: PosterProject,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val rev = project.activeRevision
    OrbitPanel(
        accentColor = if (project.favorite) c.secondary else aes.departmentAccents.atelier,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick)
    ) {
        Box {
            PosterThumbnailPreview(
                fileName = rev?.artworkFileName.orEmpty(),
                fallbackColors = rev?.artDirection?.suggestedPaletteHex.orEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(10.dp))
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(34.dp)
            ) {
                Icon(
                    if (project.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorito",
                    tint = if (project.favorite) c.secondary else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            project.title,
            style = MaterialTheme.typography.labelLarge,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "v${rev?.versionNumber ?: 1} · ${rev?.brief?.creativeMode?.label ?: "Póster"}",
            style = MaterialTheme.typography.labelSmall,
            color = c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PosterThumbnailPreview(
    fileName: String,
    fallbackColors: List<String>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bmp by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(fileName) {
        bmp = PosterExportManager.loadRevisionBitmap(context, fileName)
    }
    val top = parseHexColor(fallbackColors.getOrNull(0) ?: "#142033", Color(0xFF142033))
    val bot = parseHexColor(fallbackColors.getOrNull(1) ?: "#0084E8", Color(0xFF0084E8))
    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(top, bot))),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = "Miniatura de póster",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
