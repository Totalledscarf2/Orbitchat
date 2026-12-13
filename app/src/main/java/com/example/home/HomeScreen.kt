package com.example.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.core.firebase.IntelligenceConversation
import com.example.core.firebase.OrbitCollectionItem
import com.example.core.firebase.OrbitUserProfile
import com.example.core.firebase.SingulusIdentity
import com.example.core.network.SpotifyPlaybackState
import com.example.customization.HomeLayoutMode
import com.example.customization.HomeWidgetConfig
import com.example.customization.HomeWidgetType
import com.example.customization.LocalOrbitProfile
import com.example.customization.OrbitCustomizationViewModel
import com.example.customization.OrbitThemeProfile

const val ROUTE_HOME = "home"
const val ROUTE_INTELLIGENCE = "intelligence"
const val ROUTE_ATELIER = "atelier"
const val ROUTE_WALLPAPERS = "wallpapers"
const val ROUTE_POSTERS = "posters"
const val ROUTE_MUSIC = "music"
const val ROUTE_RADIO = "radio"
const val ROUTE_SINGULUS = "singulus"
const val ROUTE_KEYS = "llaves"
const val ROUTE_CUSTOMIZATION = "customization"
const val ROUTE_ACCOUNT = "account"

@Composable
fun OrbitHomeScreen(
    homeViewModel: HomeViewModel,
    customizationViewModel: OrbitCustomizationViewModel,
    spotifyPlayback: SpotifyPlaybackState?,
    spotifyConnected: Boolean,
    onNavigate: (String) -> Unit,
    onSearchInOrbit: (String) -> Unit,
    onToggleSpotifyPlayPause: () -> Unit,
    onSpotifyNext: () -> Unit,
    onSpotifyPrev: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val activeProfile = LocalOrbitProfile.current
    val customProfiles by customizationViewModel.customProfiles.collectAsStateWithLifecycle()

    val userProfile by homeViewModel.profile.collectAsStateWithLifecycle()
    val conversations by homeViewModel.recentConversations.collectAsStateWithLifecycle()
    val identities by homeViewModel.identities.collectAsStateWithLifecycle()
    val collections by homeViewModel.collections.collectAsStateWithLifecycle()
    val integrationStatus by homeViewModel.integrationStatus.collectAsStateWithLifecycle()
    val isSignedIn = homeViewModel.isSignedIn

    var showOrbitIdDialog by remember { mutableStateOf(false) }
    var showCollectionsDialog by remember { mutableStateOf(false) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }
    var editDesktopMode by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val latestConv = conversations.firstOrNull()
    val featuredIdentity = identities.firstOrNull { it.favorite } ?: identities.firstOrNull()

    val handleSearchSubmit: (String) -> Unit = { q ->
        val clean = q.trim()
        when (activeProfile.search.behavior) {
            "TAVILY_BUSCA" -> onSearchInOrbit(if (clean.startsWith("@")) clean else "@busca $clean")
            "INTELLIGENCE" -> onSearchInOrbit(clean)
            else -> {
                if (clean.isNotEmpty()) {
                    val lower = clean.lowercase()
                    when {
                        lower.contains("personaliza") || lower.contains("tema") || lower.contains("color") -> onNavigate(ROUTE_CUSTOMIZATION)
                        lower.contains("poster") || lower.contains("póster") || lower.contains("cartel") || lower.contains("afiche") -> onNavigate(ROUTE_POSTERS)
                        lower.contains("wallpaper") || lower.contains("fondo") -> onNavigate(ROUTE_WALLPAPERS)
                        lower.contains("atelier") || lower.contains("estética") || lower.contains("frutiger") -> onNavigate(ROUTE_ATELIER)
                        lower.contains("radio") || lower.contains("emisora") -> onNavigate(ROUTE_RADIO)
                        lower.contains("music") || lower.contains("spotify") || lower.contains("música") -> onNavigate(ROUTE_MUSIC)
                        lower.contains("singulus") || lower.contains("identidad") -> onNavigate(ROUTE_SINGULUS)
                        lower.contains("llave") || lower.contains("api key") || lower.contains("clave") || lower.contains("secreto") -> onNavigate(ROUTE_KEYS)
                        lower.contains("cuenta") || lower.contains("perfil") || lower.contains("login") -> onNavigate(ROUTE_ACCOUNT)
                        else -> onSearchInOrbit(clean)
                    }
                } else {
                    onNavigate(ROUTE_INTELLIGENCE)
                }
            }
        }
    }

    val allWidgets = activeProfile.home.widgets
    val visibleWidgets = allWidgets.filter { it.visible }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layoutMode = activeProfile.home.layoutMode
        val allowTwoColPairs = when (layoutMode) {
            HomeLayoutMode.SINGLE_COLUMN -> false
            HomeLayoutMode.TWO_COLUMNS -> maxWidth >= 340.dp
            else -> maxWidth >= 500.dp
        }
        val isFreeCanvas = layoutMode == HomeLayoutMode.FREE_CANVAS
        val sidePad = activeProfile.global.screenPaddingDp.dp
        val gapDp = activeProfile.global.itemGapDp.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = sidePad, end = sidePad, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(gapDp)
        ) {
            if (editDesktopMode) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.primary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, c.primary)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isFreeCanvas) {
                                    "Lienzo libre: arrastra en 2D, ajusta alto/ancho u oculta"
                                } else {
                                    "Modo edición: reordena, redimensiona (ancho/alto) u oculta"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = c.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showAddWidgetDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Añadir")
                            }
                            TextButton(onClick = { editDesktopMode = false }) {
                                Text("Listo")
                            }
                        }
                    }
                }
            }

            if (visibleWidgets.isEmpty()) {
                item {
                    OrbitActionButton(
                        text = "Restaurar widgets del escritorio",
                        icon = Icons.Default.RestartAlt,
                        onClick = { customizationViewModel.resetHomeDesktop() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                val groupedRows = buildWidgetRows(visibleWidgets, allowTwoColPairs)
                groupedRows.forEach { rowItems ->
                    item(key = rowItems.joinToString("_") { it.id }) {
                        if (rowItems.size == 1) {
                            val w = rowItems.first()
                            EditableWidgetWrapper(
                                widget = w,
                                index = allWidgets.indexOfFirst { it.id == w.id },
                                totalCount = allWidgets.size,
                                editMode = editDesktopMode,
                                isFreeCanvas = isFreeCanvas,
                                customizationViewModel = customizationViewModel,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                RenderHomeWidget(
                                    widget = w,
                                    profile = activeProfile,
                                    customProfiles = customProfiles,
                                    userProfile = userProfile,
                                    isSignedIn = isSignedIn,
                                    conversations = conversations,
                                    latestConv = latestConv,
                                    featuredIdentity = featuredIdentity,
                                    collections = collections,
                                    spotifyPlayback = spotifyPlayback,
                                    spotifyConnected = spotifyConnected,
                                    searchQuery = searchQuery,
                                    editDesktopMode = editDesktopMode,
                                    onSearchQueryChange = { searchQuery = it },
                                    onSubmitSearch = handleSearchSubmit,
                                    onToggleEditMode = { editDesktopMode = !editDesktopMode },
                                    onOpenCustomization = { onNavigate(ROUTE_CUSTOMIZATION) },
                                    onOpenAccount = { onNavigate(ROUTE_ACCOUNT) },
                                    onOpenCollections = { showCollectionsDialog = true },
                                    onNavigate = onNavigate,
                                    onTogglePlayPause = onToggleSpotifyPlayPause,
                                    onNext = onSpotifyNext,
                                    onPrev = onSpotifyPrev,
                                    onApplyProfile = { customizationViewModel.applyFullProfile(it) }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gapDp)
                            ) {
                                rowItems.forEach { w ->
                                    EditableWidgetWrapper(
                                        widget = w,
                                        index = allWidgets.indexOfFirst { it.id == w.id },
                                        totalCount = allWidgets.size,
                                        editMode = editDesktopMode,
                                        isFreeCanvas = isFreeCanvas,
                                        customizationViewModel = customizationViewModel,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        RenderHomeWidget(
                                            widget = w,
                                            profile = activeProfile,
                                            customProfiles = customProfiles,
                                            userProfile = userProfile,
                                            isSignedIn = isSignedIn,
                                            conversations = conversations,
                                            latestConv = latestConv,
                                            featuredIdentity = featuredIdentity,
                                            collections = collections,
                                            spotifyPlayback = spotifyPlayback,
                                            spotifyConnected = spotifyConnected,
                                            searchQuery = searchQuery,
                                            editDesktopMode = editDesktopMode,
                                            onSearchQueryChange = { searchQuery = it },
                                            onSubmitSearch = handleSearchSubmit,
                                            onToggleEditMode = { editDesktopMode = !editDesktopMode },
                                            onOpenCustomization = { onNavigate(ROUTE_CUSTOMIZATION) },
                                            onOpenAccount = { onNavigate(ROUTE_ACCOUNT) },
                                            onOpenCollections = { showCollectionsDialog = true },
                                            onNavigate = onNavigate,
                                            onTogglePlayPause = onToggleSpotifyPlayPause,
                                            onNext = onSpotifyNext,
                                            onPrev = onSpotifyPrev,
                                            onApplyProfile = { customizationViewModel.applyFullProfile(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrbitActionButton(
                        text = "Centro de Personalización",
                        icon = Icons.Default.Tune,
                        onClick = { onNavigate(ROUTE_CUSTOMIZATION) },
                        modifier = Modifier.weight(1f).testTag("home_footer_customize_btn")
                    )
                    if (editDesktopMode) {
                        OrbitActionButton(
                            text = "Restablecer",
                            icon = Icons.Default.RestartAlt,
                            accent = c.secondary,
                            onClick = { customizationViewModel.resetHomeDesktop() }
                        )
                    }
                }
            }
        }
    }

    if (showAddWidgetDialog) {
        AlertDialog(
            onDismissRequest = { showAddWidgetDialog = false },
            containerColor = c.surfaceOpaque,
            title = { Text("Añadir o mostrar widget", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HomeWidgetType.entries.forEach { wt ->
                        OrbitActionButton(
                            text = wt.defaultTitle,
                            onClick = {
                                customizationViewModel.addWidget(wt)
                                showAddWidgetDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddWidgetDialog = false }) { Text("Cerrar", color = c.textSecondary) }
            }
        )
    }

    if (showOrbitIdDialog) {
        OrbitIdAndStatusDialog(
            profile = userProfile,
            status = integrationStatus,
            spotifyConnected = spotifyConnected,
            onDismiss = { showOrbitIdDialog = false },
            onSignOut = {
                showOrbitIdDialog = false
                onSignOut()
            }
        )
    }

    if (showCollectionsDialog) {
        OrbitCollectionsDialog(
            items = collections,
            onOpenPillar = { pillar ->
                when (pillar) {
                    "intelligence" -> onNavigate(ROUTE_INTELLIGENCE)
                    "atelier" -> onNavigate(ROUTE_ATELIER)
                    "music" -> onNavigate(ROUTE_MUSIC)
                    "radio" -> onNavigate(ROUTE_RADIO)
                    "singulus" -> onNavigate(ROUTE_SINGULUS)
                }
            },
            onRemove = { homeViewModel.removeCollectionItem(it) },
            onDismiss = { showCollectionsDialog = false }
        )
    }
}

private fun buildWidgetRows(widgets: List<HomeWidgetConfig>, allowTwoColPairs: Boolean): List<List<HomeWidgetConfig>> {
    if (!allowTwoColPairs) return widgets.map { listOf(it) }
    val rows = mutableListOf<List<HomeWidgetConfig>>()
    var i = 0
    while (i < widgets.size) {
        val current = widgets[i]
        val next = widgets.getOrNull(i + 1)
        if (current.sizeSpan == 1 && next != null && next.sizeSpan == 1) {
            rows.add(listOf(current, next))
            i += 2
        } else {
            rows.add(listOf(current))
            i += 1
        }
    }
    return rows
}

@Composable
private fun EditableWidgetWrapper(
    widget: HomeWidgetConfig,
    index: Int,
    totalCount: Int,
    editMode: Boolean,
    isFreeCanvas: Boolean,
    customizationViewModel: OrbitCustomizationViewModel,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val c = LocalOrbitAesthetic.current.colors
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .then(
                if (isFreeCanvas) Modifier.offset(x = widget.offsetXdp.dp, y = widget.offsetYdp.dp)
                else Modifier
            )
            .then(
                if (editMode) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.2.dp, c.primary.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                        .background(c.primary.copy(alpha = 0.06f))
                        .padding(4.dp)
                } else Modifier
            )
    ) {
        if (editMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DragIndicator,
                    contentDescription = if (isFreeCanvas) "Mover libremente en 2D" else "Arrastrar widget",
                    tint = c.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .pointerInput(index, totalCount, isFreeCanvas, widget.id) {
                            if (isFreeCanvas) {
                                detectDragGestures { _, dragAmount ->
                                    val dxDp = (dragAmount.x / density).toInt()
                                    val dyDp = (dragAmount.y / density).toInt()
                                    if (dxDp != 0 || dyDp != 0) {
                                        customizationViewModel.updateHome { h ->
                                            h.copy(widgets = h.widgets.map {
                                                if (it.id == widget.id) {
                                                    it.copy(
                                                        offsetXdp = (it.offsetXdp + dxDp).coerceIn(-48, 48),
                                                        offsetYdp = (it.offsetYdp + dyDp).coerceIn(-24, 24)
                                                    )
                                                } else it
                                            })
                                        }
                                    }
                                }
                            } else {
                                detectVerticalDragGestures(
                                    onDragEnd = { dragAccum = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        dragAccum += dragAmount
                                        if (dragAccum > 75f && index < totalCount - 1) {
                                            customizationViewModel.moveHomeWidget(index, index + 1)
                                            dragAccum = 0f
                                        } else if (dragAccum < -75f && index > 0) {
                                            customizationViewModel.moveHomeWidget(index, index - 1)
                                            dragAccum = 0f
                                        }
                                    }
                                )
                            }
                        }
                )
                Text(widget.title, style = MaterialTheme.typography.labelSmall, color = c.primary, modifier = Modifier.weight(1f))
                if (isFreeCanvas && (widget.offsetXdp != 0 || widget.offsetYdp != 0)) {
                    IconButton(
                        onClick = {
                            customizationViewModel.updateHome { h ->
                                h.copy(widgets = h.widgets.map { if (it.id == widget.id) it.copy(offsetXdp = 0, offsetYdp = 0) else it })
                            }
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Centrar posición", tint = c.secondary, modifier = Modifier.size(14.dp))
                    }
                }
                IconButton(
                    onClick = {
                        customizationViewModel.updateHome { h ->
                            h.copy(widgets = h.widgets.map {
                                if (it.id == widget.id) it.copy(heightDp = (it.heightDp - 24).coerceIn(88, 340)) else it
                            })
                        }
                    },
                    modifier = Modifier.size(24.dp).testTag("widget_height_dec_${widget.id}")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Reducir altura", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                }
                Text("${widget.heightDp}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                IconButton(
                    onClick = {
                        customizationViewModel.updateHome { h ->
                            h.copy(widgets = h.widgets.map {
                                if (it.id == widget.id) it.copy(heightDp = (it.heightDp + 24).coerceIn(88, 340)) else it
                            })
                        }
                    },
                    modifier = Modifier.size(24.dp).testTag("widget_height_inc_${widget.id}")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Aumentar altura", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                }
                TextButton(
                    onClick = {
                        val nextSpan = if (widget.sizeSpan == 1) 2 else 1
                        customizationViewModel.updateHome { h ->
                            h.copy(widgets = h.widgets.map { if (it.id == widget.id) it.copy(sizeSpan = nextSpan) else it })
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                ) {
                    Text(if (widget.sizeSpan == 1) "1/2" else "100%", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { customizationViewModel.moveHomeWidget(index, (index - 1).coerceAtLeast(0)) }, enabled = index > 0, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = { customizationViewModel.moveHomeWidget(index, (index + 1).coerceAtMost(totalCount - 1)) }, enabled = index < totalCount - 1, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = { customizationViewModel.removeOrHideWidget(widget.id) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = "Ocultar", tint = c.secondary, modifier = Modifier.size(14.dp))
                }
            }
        }
        content()
    }
}

@Composable
private fun RenderHomeWidget(
    widget: HomeWidgetConfig,
    profile: OrbitThemeProfile,
    customProfiles: List<OrbitThemeProfile>,
    userProfile: OrbitUserProfile?,
    isSignedIn: Boolean,
    conversations: List<IntelligenceConversation>,
    latestConv: IntelligenceConversation?,
    featuredIdentity: SingulusIdentity?,
    collections: List<OrbitCollectionItem>,
    spotifyPlayback: SpotifyPlaybackState?,
    spotifyConnected: Boolean,
    searchQuery: String,
    editDesktopMode: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onToggleEditMode: () -> Unit,
    onOpenCustomization: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenCollections: () -> Unit,
    onNavigate: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onApplyProfile: (OrbitThemeProfile) -> Unit
) {
    when (widget.type) {
        HomeWidgetType.HERO_BANNER -> OrbitDesktopHeroWidget(
            profile = profile,
            userProfile = userProfile,
            isSignedIn = isSignedIn,
            searchQuery = searchQuery,
            editMode = editDesktopMode,
            onSearchQueryChange = onSearchQueryChange,
            onSubmitSearch = onSubmitSearch,
            onToggleEditMode = onToggleEditMode,
            onOpenCustomization = onOpenCustomization,
            onOpenAccount = onOpenAccount,
            heightDp = widget.heightDp
        )

        HomeWidgetType.SEARCH_BAR -> OrbitConfigurableSearchBar(
            config = profile.search,
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            onSubmit = { onSubmitSearch(searchQuery) }
        )

        HomeWidgetType.PILLARS_GRID -> OrbitConfigurablePillarGrid(
            home = profile.home,
            onNavigate = onNavigate
        )

        HomeWidgetType.INTELLIGENCE_WIDGET -> IntelligenceSummaryWidget(
            latestConv = latestConv,
            userProfile = userProfile,
            isSignedIn = isSignedIn,
            accentHex = widget.customBgHex,
            onOpen = { onNavigate(ROUTE_INTELLIGENCE) },
            modifier = Modifier.fillMaxWidth().heightIn(min = widget.heightDp.dp)
        )

        HomeWidgetType.SINGULUS_WIDGET -> SingulusSummaryWidget(
            featuredIdentity = featuredIdentity,
            isSignedIn = isSignedIn,
            accentHex = widget.customBgHex,
            onOpen = { onNavigate(ROUTE_SINGULUS) },
            modifier = Modifier.fillMaxWidth().heightIn(min = widget.heightDp.dp)
        )

        HomeWidgetType.ATELIER_SHOWCASE -> AtelierShowcaseWidget(
            profile = profile,
            heightDp = widget.heightDp,
            onOpenAtelier = { onNavigate(ROUTE_ATELIER) },
            modifier = Modifier.fillMaxWidth()
        )

        HomeWidgetType.PLAYER_WIDGET -> ConfigurablePlayerWidget(
            settings = profile.music,
            spotifyPlayback = spotifyPlayback,
            spotifyConnected = spotifyConnected,
            heightDp = widget.heightDp,
            customBgHex = widget.customBgHex,
            onOpenMusic = { onNavigate(ROUTE_MUSIC) },
            onTogglePlayPause = onTogglePlayPause,
            onPrev = onPrev,
            onNext = onNext,
            modifier = Modifier.fillMaxWidth()
        )

        HomeWidgetType.AESTHETIC_STRIP -> QuickProfileSwitcherWidget(
            activeProfileId = profile.id,
            customProfiles = customProfiles,
            onApplyProfile = onApplyProfile,
            onOpenCustomization = onOpenCustomization
        )

        HomeWidgetType.COLLECTIONS_WIDGET -> CollectionsPreviewWidget(
            items = collections,
            onOpenAll = onOpenCollections,
            onNavigate = onNavigate,
            modifier = Modifier.fillMaxWidth().heightIn(min = widget.heightDp.dp)
        )

        HomeWidgetType.CLOCK_TELEMETRY -> ClockTelemetryWidget(
            profile = profile,
            modifier = Modifier.fillMaxWidth().heightIn(min = widget.heightDp.dp)
        )
    }
}
