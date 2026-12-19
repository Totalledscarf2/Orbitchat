package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.atelier.AtelierTransformationScreen
import com.example.atelier.AtelierScreen
import com.example.atelier.AtelierViewModel
import com.example.atelier.LocalOrbitAesthetic
import com.example.core.OrbitContainer
import com.example.core.firebase.OrbitCloudSyncCoordinator
import com.example.core.firebase.OrbitFirebaseBootstrap
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.configureAppCheck
import com.example.core.firebase.signOutOrbit
import com.example.customization.NavPosition
import com.example.customization.OrbitConfigurableNavBar
import com.example.customization.OrbitConfigurableNavEntry
import com.example.customization.OrbitCustomizationScreen
import com.example.customization.OrbitCustomizationViewModel
import com.example.customization.OrbitDynamicBackground
import com.example.customization.OrbitPillarScope
import com.example.customization.OrbitPresetProfiles
import com.example.customization.OrbitProfileThemeRoot
import com.example.home.HomeViewModel
import com.example.home.KeysViewModel
import com.example.home.OrbitAccountScreen
import com.example.home.OrbitHomeScreen
import com.example.home.OrbitKeysScreen
import com.example.home.ROUTE_ACCOUNT
import com.example.home.ROUTE_ATELIER
import com.example.home.ROUTE_CUSTOMIZATION
import com.example.home.ROUTE_HOME
import com.example.home.ROUTE_INTELLIGENCE
import com.example.home.ROUTE_KEYS
import com.example.home.ROUTE_MUSIC
import com.example.home.ROUTE_RADIO
import com.example.home.ROUTE_POSTERS
import com.example.home.ROUTE_SINGULUS
import com.example.home.ROUTE_WALLPAPERS
import com.example.intelligence.CodeStudioViewModel
import com.example.intelligence.IntelligenceScreen
import com.example.intelligence.IntelligenceViewModel
import com.example.music.MusicScreen
import com.example.music.MusicViewModel
import com.example.music.OrbitMiniPlayerBar
import com.example.posters.PostersStudioScreen
import com.example.posters.PostersViewModel
import com.example.radio.RadioScreen
import com.example.radio.RadioViewModel
import com.example.singulus.SingulusScreen
import com.example.singulus.SingulusViewModel
import com.example.wallpapers.OrbitWallpapersViewModel
import com.example.wallpapers.WallpapersStudioScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {

    private val container: OrbitContainer by lazy { OrbitContainer(applicationContext) }
    private val pendingSpotifyCallbackUri = MutableStateFlow<Uri?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Vault + Firebase (if bundled or configured in Llaves) before ViewModels.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        captureSpotifyCallback(intent)

        setContent {
            val credentialManager = remember(applicationContext) {
                CredentialManager.create(applicationContext)
            }
            val authUserFlow = remember {
                OrbitFirebaseBootstrap.firebaseReadyFlow.flatMapLatest { ready ->
                    if (ready && OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
                        Firebase.auth.authStateFlow()
                    } else {
                        flowOf(null)
                    }
                }
            }
            val initialAuthUser = remember {
                if (OrbitFirebaseBootstrap.isDefaultFirebaseAppReady()) {
                    runCatching { Firebase.auth.currentUser }.getOrNull()
                } else {
                    null
                }
            }
            val currentUser by authUserFlow.collectAsStateWithLifecycle(initialValue = initialAuthUser)
            val callbackUri by pendingSpotifyCallbackUri.asStateFlow().collectAsStateWithLifecycle()

            // Launch directly into ORBIT Home without account by default; user enters Cuenta to sign in.
            key(currentUser?.uid ?: "guest") {
                OrbitEcosystemApp(
                    user = currentUser,
                    container = container,
                    credentialManager = credentialManager,
                    pendingSpotifyUri = callbackUri,
                    onConsumeSpotifyUri = { pendingSpotifyCallbackUri.value = null }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        com.example.core.ui.OrbitCompletionNotifications.foreground = true
    }

    override fun onStop() {
        com.example.core.ui.OrbitCompletionNotifications.foreground = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureSpotifyCallback(intent)
    }

    private fun captureSpotifyCallback(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "orbit" && data.host == "spotify-callback") {
            pendingSpotifyCallbackUri.value = data
        }
    }
}

@Composable
private fun OrbitEcosystemApp(
    user: FirebaseUser?,
    container: OrbitContainer,
    credentialManager: CredentialManager,
    pendingSpotifyUri: Uri?,
    onConsumeSpotifyUri: () -> Unit
) {
    val uid = user?.uid
    val scopeKey = uid ?: "guest"

    val customizationViewModel: OrbitCustomizationViewModel = viewModel(
        key = "customization_$scopeKey",
        factory = OrbitCustomizationViewModel.provideFactory(container, uid)
    )
    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$scopeKey",
        factory = HomeViewModel.provideFactory(container, uid, user?.displayName, user?.email)
    )
    val atelierViewModel: AtelierViewModel = viewModel(
        key = "atelier_$scopeKey",
        factory = AtelierViewModel.provideFactory(container, uid)
    )
    val intelligenceViewModel: IntelligenceViewModel = viewModel(
        key = "intel_$scopeKey",
        factory = IntelligenceViewModel.provideFactory(container, uid)
    )
    val codeStudioViewModel: CodeStudioViewModel = viewModel(
        key = "code_studio_$scopeKey",
        factory = CodeStudioViewModel.provideFactory(container, uid)
    )
    val musicViewModel: MusicViewModel = viewModel(
        key = "music_$scopeKey",
        factory = MusicViewModel.provideFactory(container)
    )
    val singulusViewModel: SingulusViewModel = viewModel(
        key = "singulus_$scopeKey",
        factory = SingulusViewModel.provideFactory(container, uid)
    )
    val wallpapersViewModel: OrbitWallpapersViewModel = viewModel(
        key = "wallpapers_global",
        factory = OrbitWallpapersViewModel.provideFactory(container)
    )
    val postersViewModel: PostersViewModel = viewModel(
        key = "posters_$scopeKey",
        factory = PostersViewModel.provideFactory(container, uid)
    )
    val keysViewModel: KeysViewModel = viewModel(
        key = "keys_global",
        factory = KeysViewModel.provideFactory(container)
    )
    val radioViewModel: RadioViewModel = viewModel(key = "radio_$scopeKey")

    val activeProfile by customizationViewModel.activeProfile.collectAsStateWithLifecycle()
    val atelierState by atelierViewModel.uiState.collectAsStateWithLifecycle()
    val atelierSavedPackages by atelierViewModel.savedPackages.collectAsStateWithLifecycle()
    val musicSession by musicViewModel.session.collectAsStateWithLifecycle()
    val musicState by musicViewModel.uiState.collectAsStateWithLifecycle()
    val playbackLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(musicViewModel, playbackLifecycle) {
        playbackLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            musicViewModel.observePlaybackWhileActive()
        }
    }

    val effectiveProfile = remember(activeProfile, atelierState.previewPackage) {
        atelierState.previewPackage?.let { previewPkg ->
            OrbitPresetProfiles.fromAestheticPackage(previewPkg, activeProfile)
        } ?: activeProfile
    }

    val navigationPrefs = remember(scopeKey) { container.appContext.getSharedPreferences("orbit_navigation", android.content.Context.MODE_PRIVATE) }
    val sectionRoutes = remember { setOf(ROUTE_HOME, ROUTE_INTELLIGENCE, ROUTE_ATELIER, ROUTE_WALLPAPERS, ROUTE_POSTERS, ROUTE_MUSIC, ROUTE_RADIO, ROUTE_SINGULUS, ROUTE_KEYS, ROUTE_CUSTOMIZATION, ROUTE_ACCOUNT) }
    val initialRoute = remember(scopeKey) { navigationPrefs.getString(scopeKey, ROUTE_HOME)?.takeIf { it in sectionRoutes } ?: ROUTE_HOME }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val appScope = rememberCoroutineScope()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(backStackEntry, scopeKey) {
        val route = backStackEntry?.destination?.route
        if (route != null && route in sectionRoutes) navigationPrefs.edit().putString(scopeKey, route).apply()
    }

    fun navigateToRoute(route: String) {
        if (route == currentRoute) return
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(uid) {
        if (!uid.isNullOrBlank()) {
            OrbitCloudSyncCoordinator.startSmartMemorySync(
                scope = this,
                uid = uid,
                memoryStore = container.memoryStore,
                firestoreRepo = container.firestoreRepo
            )
            OrbitCloudSyncCoordinator.startPostersSync(
                scope = this,
                uid = uid,
                posterStore = container.posterStore,
                firestoreRepo = container.firestoreRepo
            )
        }
    }

    LaunchedEffect(pendingSpotifyUri) {
        if (pendingSpotifyUri != null) {
            musicViewModel.handleOAuthCallback(pendingSpotifyUri)
            onConsumeSpotifyUri()
            navigateToRoute(ROUTE_MUSIC)
        }
    }

    OrbitProfileThemeRoot(profile = effectiveProfile) {
        val aes = LocalOrbitAesthetic.current
        val c = aes.colors

        val navEntries = remember(uid != null) {
            listOf(
                OrbitConfigurableNavEntry(ROUTE_HOME, "Inicio", "home"),
                OrbitConfigurableNavEntry(ROUTE_INTELLIGENCE, "Intel", "auto_awesome"),
                OrbitConfigurableNavEntry(ROUTE_ATELIER, "Atelier", "palette"),
                OrbitConfigurableNavEntry(ROUTE_WALLPAPERS, "Wallpapers", "wallpaper"),
                OrbitConfigurableNavEntry(ROUTE_POSTERS, "Posters", "posters"),
                OrbitConfigurableNavEntry(ROUTE_MUSIC, "Music", "library_music"),
                OrbitConfigurableNavEntry(ROUTE_RADIO, "Radio", "radio"),
                OrbitConfigurableNavEntry(ROUTE_SINGULUS, "Singulus", "face"),
                OrbitConfigurableNavEntry(ROUTE_KEYS, "Llaves", "vpn_key"),
                OrbitConfigurableNavEntry(ROUTE_CUSTOMIZATION, "Estilo", "tune"),
                OrbitConfigurableNavEntry(ROUTE_ACCOUNT, "Cuenta", "person", badgeDot = uid != null)
            )
        }

        val navPos = effectiveProfile.nav.position
        val mainContent: @Composable (Modifier) -> Unit = { scaffoldModifier ->
            Scaffold(
                modifier = scaffoldModifier,
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val playback = musicState.playbackState
                        if (playback?.track != null && currentRoute != ROUTE_MUSIC && currentRoute != ROUTE_HOME) {
                            OrbitMiniPlayerBar(
                                playback = playback,
                                onTogglePlayPause = { musicViewModel.togglePlayPause() },
                                onPrevious = { musicViewModel.previousTrack() },
                                onNext = { musicViewModel.nextTrack() },
                                onOpenMusic = { navigateToRoute(ROUTE_MUSIC) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                        if (navPos == NavPosition.BOTTOM) {
                            OrbitConfigurableNavBar(
                                navConfig = effectiveProfile.nav,
                                entries = navEntries,
                                currentRoute = currentRoute,
                                onSelect = { navigateToRoute(it) },
                                onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .then(if (navPos != NavPosition.TOP) Modifier.statusBarsPadding() else Modifier),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        val previewPkg = atelierState.previewPackage
                        if (previewPkg != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.primary.copy(alpha = 0.16f))
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "VISTA PREVIA: ${previewPkg.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    atelierViewModel.installAesthetic(previewPkg) { finalized ->
                                        customizationViewModel.applyAestheticPackage(finalized)
                                    }
                                }) {
                                    Text("Instalar", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { atelierViewModel.exitPreview() }) {
                                    Text("Salir", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = initialRoute,
                            enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) },
                            exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                            popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) },
                            popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            composable(ROUTE_HOME) {
                                OrbitHomeScreen(
                                    homeViewModel = homeViewModel,
                                    customizationViewModel = customizationViewModel,
                                    spotifyPlayback = musicState.playbackState,
                                    spotifyConnected = musicSession.connected,
                                    onNavigate = { navigateToRoute(it) },
                                    onSearchInOrbit = { query ->
                                        navigateToRoute(ROUTE_INTELLIGENCE)
                                        intelligenceViewModel.sendMessage(query)
                                    },
                                    onToggleSpotifyPlayPause = { musicViewModel.togglePlayPause() },
                                    onSpotifyNext = { musicViewModel.nextTrack() },
                                    onSpotifyPrev = { musicViewModel.previousTrack() },
                                    onSignOut = { signOutOrbit(credentialManager, appScope) }
                                )
                            }
                            composable(ROUTE_INTELLIGENCE) {
                                OrbitPillarScope(override = effectiveProfile.intelligence.override) {
                                    IntelligenceScreen(
                                        viewModel = intelligenceViewModel,
                                        codeStudioViewModel = codeStudioViewModel,
                                        workflowOwner = scopeKey,
                                        settings = effectiveProfile.intelligence,
                                        onOpenKeys = { navigateToRoute(ROUTE_KEYS) },
                                        onOpenAtelier = { navigateToRoute(ROUTE_ATELIER) },
                                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                                    )
                                }
                            }
                            composable(ROUTE_ATELIER) {
                                OrbitPillarScope(override = effectiveProfile.atelier.override) {
                                    AtelierScreen(
                                        viewModel = atelierViewModel,
                                        settings = effectiveProfile.atelier,
                                        onJumpToHomePreview = { navigateToRoute(ROUTE_HOME) },
                                        onApplyAestheticToSystem = { pkg ->
                                            customizationViewModel.applyAestheticPackage(pkg)
                                        },
                                        onGenerateWallpaperForAesthetic = { pkg ->
                                            wallpapersViewModel.selectAesthetic(pkg, loadStarterIfEmptyOrRequested = true)
                                            navigateToRoute(ROUTE_WALLPAPERS)
                                        },
                                        onOpenPostersStudio = { navigateToRoute(ROUTE_POSTERS) },
                                        onCreatePosterForAesthetic = { pkg ->
                                            postersViewModel.startNewPosterWithAesthetic(pkg)
                                            navigateToRoute(ROUTE_POSTERS)
                                        },
                                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) },
                                        onOpenCodeStudio = { pkg -> codeStudioViewModel.receiveAtelierHandoff(pkg); navigateToRoute(ROUTE_INTELLIGENCE) },
                                        onOpenTransformation = { pkg ->
                                            atelierViewModel.loadIntoCustomizer(pkg)
                                            navigateToRoute("atelier_transformation")
                                        }
                                    )
                                }
                            }
                            composable("atelier_transformation") {
                                OrbitPillarScope(override = effectiveProfile.atelier.override) {
                                    AtelierTransformationScreen(
                                        viewModel = atelierViewModel,
                                        onBack = { atelierViewModel.exitPreview(); navigateToRoute(ROUTE_ATELIER) },
                                        onJumpToHomePreview = { navigateToRoute(ROUTE_HOME) },
                                        onApplied = { customizationViewModel.applyAestheticPackage(it) },
                                        onWallpaper = { pkg ->
                                            wallpapersViewModel.selectAesthetic(pkg, loadStarterIfEmptyOrRequested = true)
                                            navigateToRoute(ROUTE_WALLPAPERS)
                                        },
                                        onPoster = { pkg ->
                                            postersViewModel.startNewPosterWithAesthetic(pkg)
                                            navigateToRoute(ROUTE_POSTERS)
                                        }
                                    )
                                }
                            }
                            composable(ROUTE_WALLPAPERS) {
                                OrbitPillarScope(override = effectiveProfile.atelier.override) {
                                    WallpapersStudioScreen(
                                        viewModel = wallpapersViewModel,
                                        availableCustomAesthetics = atelierSavedPackages,
                                        onApplyWallpaperToOrbit = { uriString, _ ->
                                            customizationViewModel.updateGlobal { g ->
                                                g.copy(
                                                    wallpaperCustomUri = uriString,
                                                    wallpaperOpacity = g.wallpaperOpacity.coerceAtLeast(0.80f)
                                                )
                                            }
                                        },
                                        onSwitchToPostersStudio = { navigateToRoute(ROUTE_POSTERS) }
                                    )
                                }
                            }
                            composable(ROUTE_POSTERS) {
                                OrbitPillarScope(override = effectiveProfile.atelier.override) {
                                    PostersStudioScreen(
                                        viewModel = postersViewModel,
                                        availableCustomAesthetics = atelierSavedPackages,
                                        onBackToAtelier = { navigateToRoute(ROUTE_ATELIER) },
                                        onSwitchToWallpapersStudio = { navigateToRoute(ROUTE_WALLPAPERS) }
                                    )
                                }
                            }
                            composable(ROUTE_MUSIC) {
                                OrbitPillarScope(override = effectiveProfile.music.override) {
                                    MusicScreen(
                                        viewModel = musicViewModel,
                                        settings = effectiveProfile.music,
                                        onOpenKeys = { navigateToRoute(ROUTE_KEYS) },
                                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                                    )
                                }
                            }
                            composable(ROUTE_RADIO) {
                                OrbitPillarScope(override = effectiveProfile.music.override) {
                                    RadioScreen(viewModel = radioViewModel)
                                }
                            }
                            composable(ROUTE_SINGULUS) {
                                OrbitPillarScope(override = effectiveProfile.singulus.override) {
                                    SingulusScreen(
                                        viewModel = singulusViewModel,
                                        settings = effectiveProfile.singulus,
                                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                                    )
                                }
                            }
                            composable(ROUTE_KEYS) {
                                OrbitKeysScreen(
                                    keysViewModel = keysViewModel,
                                    spotifyConnected = musicSession.connected,
                                    onOpenMusic = { navigateToRoute(ROUTE_MUSIC) }
                                )
                            }
                            composable(ROUTE_CUSTOMIZATION) {
                                OrbitCustomizationScreen(
                                    viewModel = customizationViewModel,
                                    onOpenWallpapersStudio = { navigateToRoute(ROUTE_WALLPAPERS) }
                                )
                            }
                            composable(ROUTE_ACCOUNT) {
                                OrbitAccountScreen(
                                    homeViewModel = homeViewModel,
                                    credentialManager = credentialManager,
                                    spotifyConnected = musicSession.connected,
                                    onOpenKeys = { navigateToRoute(ROUTE_KEYS) },
                                    onSignOut = { signOutOrbit(credentialManager, appScope) }
                                )
                            }
                        }
                    }
                }
            }
        }

        OrbitDynamicBackground {
            when (navPos) {
                NavPosition.LEFT -> Row(modifier = Modifier.fillMaxSize()) {
                    OrbitConfigurableNavBar(
                        navConfig = effectiveProfile.nav,
                        entries = navEntries,
                        currentRoute = currentRoute,
                        onSelect = { navigateToRoute(it) },
                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                    )
                    mainContent(Modifier.weight(1f).fillMaxHeight())
                }
                NavPosition.RIGHT -> Row(modifier = Modifier.fillMaxSize()) {
                    mainContent(Modifier.weight(1f).fillMaxHeight())
                    OrbitConfigurableNavBar(
                        navConfig = effectiveProfile.nav,
                        entries = navEntries,
                        currentRoute = currentRoute,
                        onSelect = { navigateToRoute(it) },
                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                    )
                }
                NavPosition.TOP -> Column(modifier = Modifier.fillMaxSize()) {
                    OrbitConfigurableNavBar(
                        navConfig = effectiveProfile.nav,
                        entries = navEntries,
                        currentRoute = currentRoute,
                        onSelect = { navigateToRoute(it) },
                        onOpenCustomization = { navigateToRoute(ROUTE_CUSTOMIZATION) }
                    )
                    mainContent(Modifier.weight(1f).fillMaxWidth())
                }
                NavPosition.BOTTOM -> mainContent(Modifier.fillMaxSize())
            }
        }
    }
}


