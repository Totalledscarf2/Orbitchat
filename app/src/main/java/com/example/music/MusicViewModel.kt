package com.example.music

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.local.CachedSpotifyTrackEntity
import com.example.core.network.SpotifyActionResult
import com.example.core.network.SpotifyAlbumItem
import com.example.core.network.SpotifyArtistItem
import com.example.core.network.SpotifyDevice
import com.example.core.network.SpotifyPlaybackRateLimit
import com.example.core.network.SpotifyPlaybackState
import com.example.core.network.SpotifyPlaylistItem
import com.example.core.network.SpotifySession
import com.example.core.network.SpotifyTrackItem
import com.example.core.network.SpotifyUserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class MusicUiState(
    val isLoading: Boolean = false,
    val profile: SpotifyUserProfile? = null,
    val playlists: List<SpotifyPlaylistItem> = emptyList(),
    val savedTracks: List<SpotifyTrackItem> = emptyList(),
    val savedAlbums: List<SpotifyAlbumItem> = emptyList(),
    val followedArtists: List<SpotifyArtistItem> = emptyList(),
    val recentlyPlayed: List<SpotifyTrackItem> = emptyList(),
    val searchResults: List<SpotifyTrackItem> = emptyList(),
    val devices: List<SpotifyDevice> = emptyList(),
    val playbackState: SpotifyPlaybackState? = null,
    val statusNotice: String? = null,
    val errorMessage: String? = null
)

class MusicViewModel(
    private val container: OrbitContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    val session: StateFlow<SpotifySession> = container.spotifyRepo.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SpotifySession())

    private val playbackMutex = Mutex()
    private var refreshLibraryJob: Job? = null
    private var playbackEpoch = 0L
    private var retryNotBeforeMs = 0L

    init {
        viewModelScope.launch {
            session.map { it.connected }.distinctUntilChanged().collect { connected ->
                if (connected) refreshAllSpotifyData(refreshPlayback = false)
            }
        }
    }

    // Called only while the Activity is STARTED; no background polling.
    suspend fun observePlaybackWhileActive() {
        session.map { it.connected }.distinctUntilChanged().collectLatest { connected ->
            if (!connected) {
                _uiState.update { it.copy(playbackState = null) }
                return@collectLatest
            }
            var failureDelay = 5_000L
            while (currentCoroutineContext().isActive) {
                val next = try {
                    val snapshot = refreshPlaybackSnapshot()
                    failureDelay = 5_000L
                    when {
                        snapshot?.isPlaying == true -> 4_000L
                        snapshot?.track != null -> 7_000L
                        else -> 10_000L
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SpotifyPlaybackRateLimit) {
                    e.retryAfterMs.coerceAtLeast(1_000L)
                } catch (e: Exception) {
                    Log.d("MusicVM", "Spotify playback refresh failed", e)
                    failureDelay = (failureDelay * 2L).coerceAtMost(40_000L)
                    failureDelay
                }
                delay(next)
            }
        }
    }

    private suspend fun readPlayback(): SpotifyPlaybackState? {
        val remaining = retryNotBeforeMs - SystemClock.elapsedRealtime()
        if (remaining > 0L) throw SpotifyPlaybackRateLimit(remaining)
        return try {
            container.spotifyRepo.getPlaybackState()
        } catch (e: SpotifyPlaybackRateLimit) {
            val now = SystemClock.elapsedRealtime()
            retryNotBeforeMs = now + e.retryAfterMs.coerceAtMost(Long.MAX_VALUE - now)
            throw e
        }
    }

    private suspend fun refreshPlaybackSnapshot(): SpotifyPlaybackState? = playbackMutex.withLock {
        val epoch = playbackEpoch
        if (!session.value.connected) return@withLock null
        val observed = readPlayback()
        if (epoch != playbackEpoch || !session.value.connected) return@withLock null
        val state = mostRecentPlayback(_uiState.value.playbackState, observed)
        _uiState.update { it.copy(playbackState = state) }
        state
    }

    suspend fun createConnectIntent(): Result<Intent> =
        container.spotifyRepo.buildAuthorizationIntent()

    fun handleOAuthCallback(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusNotice = "Completando conexión con Spotify...") }
            val res = container.spotifyRepo.handleAuthCallback(uri)
            if (res.isSuccess) {
                _uiState.update { it.copy(isLoading = false, statusNotice = null) }
                // The new connected state starts the library refresh and foreground playback observer.
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusNotice = null,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Error al conectar Spotify."
                    )
                }
            }
        }
    }

    fun disconnect() {
        playbackEpoch++
        retryNotBeforeMs = 0L
        refreshLibraryJob?.cancel()
        _uiState.update { it.copy(playbackState = null) }
        viewModelScope.launch {
            container.spotifyRepo.disconnect()
            container.localDb.spotifyTrackDao().clearAll()
            _uiState.value = MusicUiState(statusNotice = "Sesión de Spotify desconectada.")
        }
    }

    fun refreshAllSpotifyData(refreshPlayback: Boolean = true) {
        if (refreshPlayback) viewModelScope.launch {
            try {
                refreshPlaybackSnapshot()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("MusicVM", "Manual Spotify playback refresh failed", e)
            }
        }
        refreshLibraryJob?.cancel()
        refreshLibraryJob = viewModelScope.launch {
            val epoch = playbackEpoch
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val user = container.spotifyRepo.getCurrentUser()
                val playlists = runCatching { container.spotifyRepo.getUserPlaylists() }.getOrDefault(emptyList())
                val saved = runCatching { container.spotifyRepo.getSavedTracks() }.getOrDefault(emptyList())
                val albums = runCatching { container.spotifyRepo.getSavedAlbums() }.getOrDefault(emptyList())
                val artists = runCatching { container.spotifyRepo.getFollowedArtists() }.getOrDefault(emptyList())
                val recent = runCatching { container.spotifyRepo.getRecentlyPlayed() }.getOrDefault(emptyList())
                val devices = runCatching { container.spotifyRepo.getAvailableDevices() }.getOrDefault(emptyList())
                if (epoch != playbackEpoch || !currentCoroutineContext().isActive) return@launch

                if (recent.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    container.localDb.spotifyTrackDao().upsertAll(
                        recent.mapIndexed { idx, t ->
                            CachedSpotifyTrackEntity(
                                id = t.id.ifBlank { "${t.title}_$idx" },
                                title = t.title,
                                artist = t.artist,
                                album = t.album,
                                imageUrl = t.imageUrl,
                                uri = t.uri,
                                durationMs = t.durationMs,
                                playedAtMs = now - idx * 1000L
                            )
                        }
                    )
                }

                if (epoch != playbackEpoch || !currentCoroutineContext().isActive) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profile = user,
                        playlists = playlists,
                        savedTracks = saved,
                        savedAlbums = albums,
                        followedArtists = artists,
                        recentlyPlayed = recent,
                        devices = devices,
                        statusNotice = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MusicVM", "Spotify sync failed", e)
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "No se pudo sincronizar Spotify.")
                }
            }
        }
    }

    fun searchSpotify(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val results = container.spotifyRepo.searchTracks(q)
                _uiState.update { it.copy(isLoading = false, searchResults = results) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Error en búsqueda.") }
            }
        }
    }

    fun playUri(uri: String?, deviceId: String? = null) {
        val target = when {
            uri.isNullOrBlank() -> SpotifyPlaybackTarget.Playing(true)
            uri.startsWith("spotify:track:") || uri.startsWith("spotify:episode:") -> SpotifyPlaybackTarget.Track(uri)
            else -> SpotifyPlaybackTarget.ContextStarted
        }
        runPlayerCommand { target to container.spotifyRepo.playUri(uri, deviceId) }
    }

    fun togglePlayPause() {
        runPlayerCommand { before ->
            val playing = before?.isPlaying == true
            SpotifyPlaybackTarget.Playing(!playing) to
                if (playing) container.spotifyRepo.pausePlayback() else container.spotifyRepo.playUri(null)
        }
    }

    fun nextTrack() {
        runPlayerCommand { SpotifyPlaybackTarget.TrackChanged to container.spotifyRepo.nextTrack() }
    }

    fun previousTrack() {
        runPlayerCommand { SpotifyPlaybackTarget.TrackChanged to container.spotifyRepo.previousTrack() }
    }

    fun toggleSaveTrack(track: SpotifyTrackItem) {
        if (track.id.isBlank()) return
        viewModelScope.launch {
            val res = container.spotifyRepo.toggleSaveTrack(track.id, track.saved)
            if (res.isSuccess) {
                val nowSaved = res.getOrDefault(!track.saved)
                _uiState.update { state ->
                    state.copy(
                        searchResults = state.searchResults.map { if (it.id == track.id) it.copy(saved = nowSaved) else it },
                        savedTracks = if (nowSaved) state.savedTracks else state.savedTracks.filterNot { it.id == track.id }
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.localizedMessage) }
            }
        }
    }

    fun bookmarkTrack(track: SpotifyTrackItem) {
        viewModelScope.launch {
            container.firestoreRepo.addToCollection(
                pillar = "music",
                refId = track.id.ifBlank { track.uri },
                title = track.title,
                subtitle = "${track.artist} · ${track.album}"
            )
            _uiState.update { it.copy(statusNotice = "'${track.title}' guardado en Colecciones ORBIT.") }
        }
    }

    fun clearNotices() {
        _uiState.update { it.copy(errorMessage = null, statusNotice = null) }
    }

    private fun runPlayerCommand(command: suspend (SpotifyPlaybackState?) -> Pair<SpotifyPlaybackTarget, SpotifyActionResult>) {
        viewModelScope.launch {
            val epoch = playbackEpoch
            playbackMutex.withLock {
                if (epoch != playbackEpoch || !session.value.connected) return@withLock
                val visible = _uiState.value.playbackState
                val before = try {
                    mostRecentPlayback(visible, readPlayback())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: SpotifyPlaybackRateLimit) {
                    _uiState.update { it.copy(statusNotice = "Spotify pidió esperar unos segundos antes de volver a usar el reproductor.") }
                    return@withLock
                } catch (_: Exception) {
                    visible
                }
                if (epoch != playbackEpoch) return@withLock
                val (target, result) = command(before)
                if (epoch != playbackEpoch) return@withLock
                when (result) {
                    SpotifyActionResult.Success -> {
                        val confirmed = try {
                            confirmSpotifyPlayback(before, target, ::readPlayback)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.d("MusicVM", "Spotify has not confirmed the playback change yet", e)
                            before
                        }
                        if (epoch == playbackEpoch && session.value.connected) {
                            _uiState.update { it.copy(playbackState = confirmed, statusNotice = null, errorMessage = null) }
                        }
                    }
                    is SpotifyActionResult.Blocked -> _uiState.update { it.copy(statusNotice = result.reason) }
                    is SpotifyActionResult.Error -> _uiState.update { it.copy(errorMessage = result.message) }
                }
            }
        }
    }

    companion object {
        fun provideFactory(container: OrbitContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { MusicViewModel(container) }
            }
    }
}
