package com.example.music

import android.content.Intent
import android.net.Uri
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
import com.example.core.network.SpotifyPlaybackState
import com.example.core.network.SpotifyPlaylistItem
import com.example.core.network.SpotifySession
import com.example.core.network.SpotifyTrackItem
import com.example.core.network.SpotifyUserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

    init {
        viewModelScope.launch {
            session.collect { sess ->
                if (sess.connected) {
                    refreshAllSpotifyData()
                }
            }
        }
    }

    suspend fun createConnectIntent(): Result<Intent> =
        container.spotifyRepo.buildAuthorizationIntent()

    fun handleOAuthCallback(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusNotice = "Completando conexión con Spotify...") }
            val res = container.spotifyRepo.handleAuthCallback(uri)
            if (res.isSuccess) {
                refreshAllSpotifyData()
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
        viewModelScope.launch {
            container.spotifyRepo.disconnect()
            container.localDb.spotifyTrackDao().clearAll()
            _uiState.value = MusicUiState(statusNotice = "Sesión de Spotify desconectada.")
        }
    }

    fun refreshAllSpotifyData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val user = container.spotifyRepo.getCurrentUser()
                val playlists = runCatching { container.spotifyRepo.getUserPlaylists() }.getOrDefault(emptyList())
                val saved = runCatching { container.spotifyRepo.getSavedTracks() }.getOrDefault(emptyList())
                val albums = runCatching { container.spotifyRepo.getSavedAlbums() }.getOrDefault(emptyList())
                val artists = runCatching { container.spotifyRepo.getFollowedArtists() }.getOrDefault(emptyList())
                val recent = runCatching { container.spotifyRepo.getRecentlyPlayed() }.getOrDefault(emptyList())
                val devices = runCatching { container.spotifyRepo.getAvailableDevices() }.getOrDefault(emptyList())
                val playback = runCatching { container.spotifyRepo.getPlaybackState() }.getOrNull()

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
                        playbackState = playback,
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
        viewModelScope.launch {
            handlePlayerAction(container.spotifyRepo.playUri(uri, deviceId))
        }
    }

    fun togglePlayPause() {
        viewModelScope.launch {
            val playing = _uiState.value.playbackState?.isPlaying == true
            val res = if (playing) container.spotifyRepo.pausePlayback() else container.spotifyRepo.playUri(null)
            handlePlayerAction(res)
        }
    }

    fun nextTrack() {
        viewModelScope.launch { handlePlayerAction(container.spotifyRepo.nextTrack()) }
    }

    fun previousTrack() {
        viewModelScope.launch { handlePlayerAction(container.spotifyRepo.previousTrack()) }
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

    private suspend fun handlePlayerAction(result: SpotifyActionResult) {
        when (result) {
            is SpotifyActionResult.Success -> {
                val state = runCatching { container.spotifyRepo.getPlaybackState() }.getOrNull()
                _uiState.update { it.copy(playbackState = state, statusNotice = null, errorMessage = null) }
            }
            is SpotifyActionResult.Blocked -> {
                _uiState.update { it.copy(statusNotice = result.reason) }
            }
            is SpotifyActionResult.Error -> {
                _uiState.update { it.copy(errorMessage = result.message) }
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
