package com.example.radio

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class RadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val favicon: String = "",
    val country: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val codec: String = ""
) {
    fun toStorage(): String = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("streamUrl", streamUrl)
        put("favicon", favicon)
        put("country", country)
        put("tags", tags)
        put("bitrate", bitrate)
        put("codec", codec)
    }.toString()

    companion object {
        fun fromStorage(raw: String): RadioStation? = runCatching {
            val o = JSONObject(raw)
            RadioStation(
                id = o.optString("id"),
                name = o.optString("name"),
                streamUrl = o.optString("streamUrl"),
                favicon = o.optString("favicon"),
                country = o.optString("country"),
                tags = o.optString("tags"),
                bitrate = o.optInt("bitrate"),
                codec = o.optString("codec")
            ).takeIf { it.id.isNotBlank() && it.streamUrl.isNotBlank() }
        }.getOrNull()
    }
}

data class RadioUiState(
    val stations: List<RadioStation> = emptyList(),
    val favorites: List<RadioStation> = emptyList(),
    val isLoading: Boolean = false,
    val isBuffering: Boolean = false,
    val playingStation: RadioStation? = null,
    val isPlaying: Boolean = false,
    val errorMessage: String? = null
)

class RadioViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("orbit_radio", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val _uiState = MutableStateFlow(
        RadioUiState(favorites = readFavorites())
    )
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playerPrepared = false

    init {
        loadPopular()
    }

    fun loadPopular() = requestStations(null)

    fun searchStations(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) loadPopular() else requestStations(clean)
    }

    private fun requestStations(query: String?) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val results = fetchStations(query)
                _uiState.update {
                    it.copy(
                        stations = results,
                        isLoading = false,
                        errorMessage = if (results.isEmpty()) "No encontramos emisoras para esa búsqueda." else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage?.takeIf(String::isNotBlank)
                            ?: "No se pudo conectar con el catálogo de radio."
                    )
                }
            }
        }
    }

    private suspend fun fetchStations(query: String?): List<RadioStation> = withContext(Dispatchers.IO) {
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("de1.api.radio-browser.info")
            .addPathSegments("json/stations/search")
            .addQueryParameter("hidebroken", "true")
            .addQueryParameter("order", "clickcount")
            .addQueryParameter("reverse", "true")
            .addQueryParameter("limit", "50")
            .apply { if (!query.isNullOrBlank()) addQueryParameter("name", query) }
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ORBIT Android/1.0")
            .header("Accept", "application/json")
            .get()
            .build()

        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Catálogo de radio respondió HTTP ${response.code}.")
            }
            val payload = response.body?.string().orEmpty()
            val array = JSONArray(payload)
            buildList {
                val seen = HashSet<String>()
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val stream = item.optString("url_resolved", item.optString("url")).trim()
                    val name = item.optString("name").trim()
                    if (name.isBlank() || !(stream.startsWith("https://") || stream.startsWith("http://"))) continue
                    val id = item.optString("stationuuid").ifBlank { stream }
                    if (!seen.add(id)) continue
                    add(
                        RadioStation(
                            id = id,
                            name = name,
                            streamUrl = stream,
                            favicon = item.optString("favicon"),
                            country = item.optString("country"),
                            tags = item.optString("tags"),
                            bitrate = item.optInt("bitrate"),
                            codec = item.optString("codec")
                        )
                    )
                }
            }
        }
    }

    fun toggleFavorite(station: RadioStation) {
        val current = _uiState.value.favorites
        val updated = if (current.any { it.id == station.id }) {
            current.filterNot { it.id == station.id }
        } else {
            (current + station).distinctBy { it.id }
        }
        preferences.edit().putStringSet(FAVORITES_KEY, updated.map { it.toStorage() }.toSet()).apply()
        _uiState.update { it.copy(favorites = updated) }
    }

    fun playStation(station: RadioStation) {
        if (_uiState.value.playingStation?.id == station.id && mediaPlayer != null) {
            togglePlayback()
            return
        }

        releasePlayer()
        _uiState.update {
            it.copy(
                playingStation = station,
                isPlaying = false,
                isBuffering = true,
                errorMessage = null
            )
        }

        val player = MediaPlayer()
        mediaPlayer = player
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer === prepared) {
                    playerPrepared = true
                    runCatching { prepared.start() }
                        .onSuccess {
                            _uiState.update { it.copy(isBuffering = false, isPlaying = true, errorMessage = null) }
                        }
                        .onFailure { handlePlaybackError("No se pudo iniciar esta emisora.") }
                }
            }
            player.setOnInfoListener { activePlayer, what, _ ->
                if (mediaPlayer === activePlayer) {
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START ->
                            _uiState.update { it.copy(isBuffering = true) }
                        MediaPlayer.MEDIA_INFO_BUFFERING_END ->
                            _uiState.update { it.copy(isBuffering = false) }
                    }
                }
                false
            }
            player.setOnErrorListener { activePlayer, _, _ ->
                if (mediaPlayer === activePlayer) {
                    handlePlaybackError("La emisora no respondió o su flujo dejó de estar disponible.")
                }
                true
            }
            player.setDataSource(station.streamUrl)
            player.prepareAsync()
        } catch (e: Exception) {
            handlePlaybackError(e.localizedMessage ?: "No se pudo abrir el flujo de audio.")
        }
    }

    fun togglePlayback() {
        val player = mediaPlayer ?: return
        if (!playerPrepared) return
        try {
            if (player.isPlaying) {
                player.pause()
                _uiState.update { it.copy(isPlaying = false) }
            } else {
                player.start()
                _uiState.update { it.copy(isPlaying = true, isBuffering = false) }
            }
        } catch (_: IllegalStateException) {
            handlePlaybackError("La reproducción se interrumpió. Vuelve a elegir la emisora.")
        }
    }

    fun stopPlayback() {
        releasePlayer()
        _uiState.update { it.copy(playingStation = null, isPlaying = false, isBuffering = false) }
    }

    private fun handlePlaybackError(message: String) {
        releasePlayer()
        _uiState.update {
            it.copy(isPlaying = false, isBuffering = false, errorMessage = message)
        }
    }

    private fun releasePlayer() {
        val old = mediaPlayer
        mediaPlayer = null
        playerPrepared = false
        runCatching { old?.reset() }
        runCatching { old?.release() }
    }

    private fun readFavorites(): List<RadioStation> {
        return (preferences.getStringSet(FAVORITES_KEY, emptySet()) ?: emptySet())
            .mapNotNull(RadioStation::fromStorage)
            .distinctBy { it.id }
            .sortedBy { it.name.lowercase() }
    }

    override fun onCleared() {
        releasePlayer()
        http.connectionPool.evictAll()
        http.cache?.close()
        super.onCleared()
    }

    private companion object {
        const val FAVORITES_KEY = "favorite_stations"
    }
}
