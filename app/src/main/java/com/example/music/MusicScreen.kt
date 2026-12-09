package com.example.music

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.OrbitActionButton
import com.example.atelier.OrbitAdaptiveTextField
import com.example.atelier.OrbitDepartmentHeader
import com.example.atelier.OrbitFilterChip
import com.example.atelier.OrbitPanel
import com.example.atelier.chipShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.atelier.AestheticFrameStyle
import com.example.core.network.SecretsConfig
import com.example.core.network.SpotifyPlaybackState
import com.example.core.network.SpotifyRepository
import com.example.core.network.SpotifyTrackItem
import com.example.customization.MusicPlayerPillarSettings
import com.example.home.ConfigurablePlayerWidget
import kotlinx.coroutines.launch

@Composable
fun MusicScreen(
    viewModel: MusicViewModel,
    settings: MusicPlayerPillarSettings = MusicPlayerPillarSettings(),
    onOpenKeys: () -> Unit = {},
    onOpenCustomization: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.music

    val integrationStatus by SecretsConfig.statusFlow.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Library, 1=Search, 2=Recent, 3=Devices
    var searchQuery by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        OrbitDepartmentHeader(
            title = "Music",
            subtitle = "Experiencia Spotify Web API · Biblioteca y control de dispositivos",
            accent = accent,
            badge = uiState.profile?.let {
                "${it.displayName.uppercase()} · ${if (it.isPremium) "SPOTIFY PREMIUM" else "CUENTA FREE"}"
            } ?: if (integrationStatus.spotifyConfigured) "SPOTIFY PKCE LISTO" else "LLAVE SPOTIFY PENDIENTE",
            trailing = {
                Row {
                    IconButton(onClick = onOpenCustomization, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Default.Tune, contentDescription = "Personalizar reproductor Music", tint = accent)
                    }
                    if (session.connected) {
                        IconButton(onClick = { viewModel.refreshAllSpotifyData() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.Refresh, contentDescription = "Actualizar Spotify", tint = accent)
                        }
                        IconButton(onClick = { viewModel.disconnect() }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.Logout, contentDescription = "Desconectar Spotify", tint = c.textSecondary)
                        }
                    }
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        ConfigurablePlayerWidget(
            settings = settings,
            spotifyPlayback = uiState.playbackState,
            spotifyConnected = session.connected,
            heightDp = if (settings.playerLayout == "MINIMAL_BAR") 156 else 186,
            customBgHex = "",
            onOpenMusic = {},
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onPrev = { viewModel.previousTrack() },
            onNext = { viewModel.nextTrack() },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        if (!session.connected) {
            OrbitPanel(accentColor = accent, frameLabel = "SPOTIFY_CONNECT.EXE") {
                Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = accent, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(8.dp))
                Text("Conecta tu cuenta de Spotify", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "ORBIT utiliza OAuth 2.0 con PKCE sin exponer secretos en la app. Accede a tus playlists, álbumes, artistas, favoritos, historial reciente y control de reproducción en dispositivos compatibles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                if (!integrationStatus.spotifyConfigured) {
                    Text(
                        "Agrega tu clave de Spotify (Client ID) en el apartado Llaves y registra '${SpotifyRepository.REDIRECT_URI}' como Redirect URI en tu Spotify Developer Dashboard.",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.secondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OrbitActionButton(
                        text = "Configurar clave de Spotify en Llaves",
                        icon = Icons.Default.Tune,
                        onClick = onOpenKeys,
                        accent = c.secondary,
                        modifier = Modifier.fillMaxWidth().testTag("music_open_keys_button")
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OrbitActionButton(
                    text = "Conectar con Spotify",
                    icon = Icons.Default.LibraryMusic,
                    enabled = integrationStatus.spotifyConfigured,
                    onClick = {
                        scope.launch {
                            viewModel.createConnectIntent()
                                .onSuccess { intent -> context.startActivity(intent) }
                                .onFailure { err ->
                                    Toast.makeText(context, err.localizedMessage, Toast.LENGTH_LONG).show()
                                }
                        }
                    },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth().testTag("spotify_connect_button")
                )
            }
            return
        }

        // Connected UI
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                0 to "Biblioteca",
                1 to "Buscar",
                2 to "Recientes",
                3 to "Dispositivos (${uiState.devices.size})"
            ).forEach { (idx, label) ->
                OrbitFilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = label,
                    accent = accent
                )
            }
        }

        uiState.statusNotice?.let { notice ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = c.secondary, contentPadding = PaddingValues(12.dp)) {
                Text(notice, style = MaterialTheme.typography.bodyMedium, color = c.secondary)
            }
        }

        uiState.errorMessage?.let { err ->
            Spacer(Modifier.height(6.dp))
            OrbitPanel(accentColor = MaterialTheme.colorScheme.error, contentPadding = PaddingValues(12.dp)) {
                Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        if (uiState.isLoading) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                Text("Sincronizando con Spotify Web API...", style = MaterialTheme.typography.labelMedium, color = accent)
            }
        }

        Spacer(Modifier.height(8.dp))

        when (activeTab) {
            0 -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    Text("TUS LISTAS DE REPRODUCCIÓN (${uiState.playlists.size})", style = MaterialTheme.typography.labelMedium, color = accent)
                }
                items(uiState.playlists, key = { it.id }) { pl ->
                    val artShape = musicArtworkShape(aes.frameStyle, settings.playerLayout == "VINYL_ORBIT", aes.chipShape())
                    OrbitPanel(
                        onClick = { viewModel.playUri(pl.uri) },
                        contentPadding = PaddingValues(12.dp),
                        frameLabel = "PLAYLIST.M3U",
                        compactFrame = true
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (pl.imageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = pl.imageUrl,
                                    contentDescription = pl.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(artShape)
                                        .then(musicArtworkBorder(aes.frameStyle, c.border, accent, artShape))
                                )
                            } else {
                                Box(
                                    Modifier
                                        .size(52.dp)
                                        .clip(artShape)
                                        .background(c.surfaceElevated)
                                        .then(musicArtworkBorder(aes.frameStyle, c.border, accent, artShape))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.trackCount} canciones · ${pl.owner}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            }
                            Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir playlist", tint = accent)
                        }
                    }
                }

                if (uiState.savedAlbums.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("ÁLBUMES GUARDADOS (${uiState.savedAlbums.size})", style = MaterialTheme.typography.labelMedium, color = accent)
                    }
                    items(uiState.savedAlbums, key = { it.id }) { al ->
                        val artShape = musicArtworkShape(aes.frameStyle, settings.playerLayout == "VINYL_ORBIT", aes.chipShape())
                        OrbitPanel(
                            onClick = { viewModel.playUri(al.uri) },
                            contentPadding = PaddingValues(12.dp),
                            frameLabel = "ALBUM.DIR",
                            compactFrame = true
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (al.imageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = al.imageUrl,
                                        contentDescription = al.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(artShape)
                                            .then(musicArtworkBorder(aes.frameStyle, c.border, accent, artShape))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(al.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(al.artist, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                }
                            }
                        }
                    }
                }

                if (uiState.followedArtists.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("ARTISTAS SEGUIDOS (${uiState.followedArtists.size})", style = MaterialTheme.typography.labelMedium, color = accent)
                    }
                    items(uiState.followedArtists, key = { it.id }) { ar ->
                        OrbitPanel(
                            onClick = { viewModel.playUri(ar.uri) },
                            contentPadding = PaddingValues(12.dp),
                            frameLabel = "ARTIST.LNK",
                            compactFrame = true
                        ) {
                            Text(ar.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            if (ar.genres.isNotBlank()) {
                                Text(ar.genres, style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text("CANCIONES GUARDADAS (${uiState.savedTracks.size})", style = MaterialTheme.typography.labelMedium, color = accent)
                }
                items(uiState.savedTracks, key = { "saved_${it.id}_${it.title}" }) { track ->
                    SpotifyTrackRow(
                        track = track,
                        accent = accent,
                        preferVinyl = settings.playerLayout == "VINYL_ORBIT",
                        onPlay = { viewModel.playUri(track.uri) },
                        onToggleSave = { viewModel.toggleSaveTrack(track) },
                        onBookmark = { viewModel.bookmarkTrack(track) }
                    )
                }
            }

            1 -> Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OrbitAdaptiveTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Buscar canciones o artistas en Spotify...",
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OrbitActionButton(
                        text = "Buscar",
                        icon = Icons.Default.Search,
                        onClick = { viewModel.searchSpotify(searchQuery) },
                        accent = accent
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(uiState.searchResults, key = { "sr_${it.id}_${it.uri}" }) { track ->
                        SpotifyTrackRow(
                            track = track,
                            accent = accent,
                            preferVinyl = settings.playerLayout == "VINYL_ORBIT",
                            onPlay = { viewModel.playUri(track.uri) },
                            onToggleSave = { viewModel.toggleSaveTrack(track) },
                            onBookmark = { viewModel.bookmarkTrack(track) }
                        )
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(uiState.recentlyPlayed, key = { "rec_${it.id}_${it.title.hashCode()}" }) { track ->
                    SpotifyTrackRow(
                        track = track,
                        accent = accent,
                        preferVinyl = settings.playerLayout == "VINYL_ORBIT",
                        onPlay = { viewModel.playUri(track.uri) },
                        onToggleSave = { viewModel.toggleSaveTrack(track) },
                        onBookmark = { viewModel.bookmarkTrack(track) }
                    )
                }
            }

            3 -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (uiState.devices.isEmpty()) {
                    item {
                        OrbitPanel(frameLabel = "CONNECT.SYS", compactFrame = true) {
                            Text("No hay dispositivos Spotify Connect activos.", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Text("Abre Spotify en este móvil o en tu ordenador para activar la reproducción remota.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                        }
                    }
                }
                items(uiState.devices, key = { it.id.ifBlank { it.name } }) { dev ->
                    OrbitPanel(
                        accentColor = if (dev.active) accent else null,
                        onClick = { viewModel.playUri(null, dev.id) },
                        frameLabel = "DEVICE.DLL",
                        compactFrame = true
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Speaker, contentDescription = null, tint = if (dev.active) accent else c.textSecondary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                Text("${dev.type} · ${if (dev.active) "ACTIVO" else "Disponible"}", style = MaterialTheme.typography.labelSmall, color = if (dev.active) accent else c.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun musicArtworkShape(
    frameStyle: AestheticFrameStyle,
    preferVinyl: Boolean,
    defaultShape: androidx.compose.ui.graphics.Shape
): androidx.compose.ui.graphics.Shape = when {
    frameStyle == AestheticFrameStyle.KITSCH_DINER_CHROME || preferVinyl -> CircleShape
    frameStyle == AestheticFrameStyle.BRUTALIST_INK_BLOCK ||
        frameStyle == AestheticFrameStyle.RETRO_OS_BEVEL ||
        frameStyle == AestheticFrameStyle.LOMO_FILM_STRIP -> RoundedCornerShape(0.dp)
    else -> defaultShape
}

private fun musicArtworkBorder(
    frameStyle: AestheticFrameStyle,
    borderColor: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color,
    shape: androidx.compose.ui.graphics.Shape
): Modifier = when (frameStyle) {
    AestheticFrameStyle.BRUTALIST_INK_BLOCK,
    AestheticFrameStyle.RETRO_OS_BEVEL -> Modifier.border(2.dp, borderColor, shape)
    AestheticFrameStyle.LOMO_FILM_STRIP -> Modifier.border(2.5.dp, androidx.compose.ui.graphics.Color(0xFF0A0908), shape)
    AestheticFrameStyle.KITSCH_DINER_CHROME -> Modifier.border(2.dp, accent.copy(alpha = 0.85f), shape)
    AestheticFrameStyle.GLITTER_Y2K_BLING -> Modifier.border(1.5.dp, accent, shape)
    else -> Modifier
}

@Composable
private fun SpotifyTrackRow(
    track: SpotifyTrackItem,
    accent: androidx.compose.ui.graphics.Color,
    preferVinyl: Boolean = false,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
    onBookmark: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val artShape = musicArtworkShape(aes.frameStyle, preferVinyl, aes.chipShape())
    OrbitPanel(
        onClick = onPlay,
        contentPadding = PaddingValues(10.dp),
        frameLabel = "TRACK.MP3",
        compactFrame = true
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (track.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = track.imageUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(artShape)
                        .then(musicArtworkBorder(aes.frameStyle, c.border, accent, artShape))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.artist} · ${track.album}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onToggleSave, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    if (track.saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Guardar en favoritos",
                    tint = if (track.saved) accent else c.textSecondary
                )
            }
            IconButton(onClick = onBookmark, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Guardar en Colecciones", tint = c.secondary)
            }
        }
    }
}

@Composable
fun OrbitMiniPlayerBar(
    playback: SpotifyPlaybackState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenMusic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val accent = aes.departmentAccents.music
    val track = playback.track ?: return
    val artShape = musicArtworkShape(aes.frameStyle, aes.layout.musicPlayerLayout == "VINYL_ORBIT", aes.chipShape())

    OrbitPanel(
        accentColor = accent,
        onClick = onOpenMusic,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        frameLabel = "NOW_PLAYING.EXE",
        compactFrame = true,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (track.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = track.imageUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(artShape)
                        .then(musicArtworkBorder(aes.frameStyle, c.border, accent, artShape))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${track.artist} · ${playback.activeDeviceName}", style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onPrevious, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Anterior", tint = c.textPrimary)
            }
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pausar" else "Reproducir",
                    tint = accent
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.SkipNext, contentDescription = "Siguiente", tint = c.textPrimary)
            }
        }
    }
}
