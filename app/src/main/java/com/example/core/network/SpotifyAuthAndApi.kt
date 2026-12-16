package com.example.core.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

private val Context.spotifyDataStore by preferencesDataStore(name = "orbit_spotify_prefs")

data class SpotifySession(
    val connected: Boolean = false,
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L
)

data class SpotifyUserProfile(
    val id: String,
    val displayName: String,
    val product: String,
    val avatarUrl: String
) {
    val isPremium: Boolean get() = product.equals("premium", ignoreCase = true)
}

data class SpotifyTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val imageUrl: String,
    val uri: String,
    val durationMs: Long,
    val saved: Boolean = false,
    val linkedFromUri: String = ""
)

data class SpotifyPlaylistItem(
    val id: String,
    val name: String,
    val owner: String,
    val trackCount: Int,
    val imageUrl: String,
    val uri: String
)

data class SpotifyAlbumItem(
    val id: String,
    val name: String,
    val artist: String,
    val imageUrl: String,
    val uri: String
)

data class SpotifyArtistItem(
    val id: String,
    val name: String,
    val genres: String,
    val imageUrl: String,
    val uri: String
)

data class SpotifyDevice(
    val id: String,
    val name: String,
    val type: String,
    val active: Boolean
)

data class SpotifyPlaybackState(
    val isPlaying: Boolean = false,
    val track: SpotifyTrackItem? = null,
    val progressMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeDeviceName: String = "",
    val activeDeviceId: String = "",
    val changedAtMs: Long = 0L
)

sealed interface SpotifyActionResult {
    data object Success : SpotifyActionResult
    data class Blocked(val reason: String) : SpotifyActionResult
    data class Error(val message: String) : SpotifyActionResult
}

class SpotifyRepository(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        const val REDIRECT_URI = "orbit://spotify-callback"
        private const val SCOPES =
            "user-read-private user-read-email user-library-read user-library-modify " +
                "playlist-read-private user-follow-read user-read-recently-played " +
                "user-read-playback-state user-modify-playback-state"

        private val KEY_ACCESS = stringPreferencesKey("access_token")
        private val KEY_REFRESH = stringPreferencesKey("refresh_token")
        private val KEY_EXPIRES_AT = longPreferencesKey("expires_at_ms")
        private val KEY_VERIFIER = stringPreferencesKey("pkce_verifier")
        private val KEY_STATE = stringPreferencesKey("oauth_state")
    }

    private val tokenMutex = Mutex()

    val sessionFlow: Flow<SpotifySession> = context.spotifyDataStore.data.map { prefs ->
        val access = prefs[KEY_ACCESS].orEmpty()
        SpotifySession(
            connected = access.isNotBlank(),
            accessToken = access,
            refreshToken = prefs[KEY_REFRESH].orEmpty(),
            expiresAtMs = prefs[KEY_EXPIRES_AT] ?: 0L
        )
    }

    suspend fun buildAuthorizationIntent(): Result<Intent> {
        val clientId = SecretsConfig.spotifyClientId
        if (clientId.isBlank()) {
            return Result.failure(IllegalStateException("Clave de Spotify (Client ID) no configurada. Agrégala en el apartado Llaves."))
        }
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        val state = generateCodeVerifier().take(24)

        context.spotifyDataStore.edit { prefs ->
            prefs[KEY_VERIFIER] = verifier
            prefs[KEY_STATE] = state
        }

        val uri = Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .build()

        return Result.success(Intent(Intent.ACTION_VIEW, uri))
    }

    suspend fun handleAuthCallback(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Spotify autorizó con error: $error"))
        }
        val code = uri.getQueryParameter("code")
            ?: return@withContext Result.failure(IllegalStateException("Falta el código de autorización de Spotify."))
        val returnedState = uri.getQueryParameter("state").orEmpty()
        val prefs = context.spotifyDataStore.data.first()
        val expectedState = prefs[KEY_STATE].orEmpty()
        val verifier = prefs[KEY_VERIFIER].orEmpty()

        if (expectedState.isNotBlank() && returnedState != expectedState) {
            return@withContext Result.failure(IllegalStateException("Estado OAuth inválido (protección CSRF)."))
        }
        val clientId = SecretsConfig.spotifyClientId
        if (clientId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Clave de Spotify (Client ID) faltante en Llaves."))
        }

        val form = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("code_verifier", verifier)
            .build()

        val req = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .post(form)
            .build()

        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("Error al intercambiar token Spotify HTTP ${res.code}: ${raw.take(200)}"))
            }
            val json = JSONObject(raw)
            val access = json.getString("access_token")
            val refresh = json.optString("refresh_token", "")
            val expiresIn = json.optLong("expires_in", 3600L)
            context.spotifyDataStore.edit { editPrefs ->
                editPrefs[KEY_ACCESS] = access
                if (refresh.isNotBlank()) editPrefs[KEY_REFRESH] = refresh
                editPrefs[KEY_EXPIRES_AT] = System.currentTimeMillis() + (expiresIn * 1000L)
                editPrefs.remove(KEY_VERIFIER)
                editPrefs.remove(KEY_STATE)
            }
            Result.success(Unit)
        }
    }

    suspend fun disconnect() = tokenMutex.withLock {
        context.spotifyDataStore.edit { it.clear() }
        Unit
    }

    private suspend fun getValidAccessToken(): String = tokenMutex.withLock { readAccessToken() }

    private suspend fun readAccessToken(): String = withContext(Dispatchers.IO) {
        val prefs = context.spotifyDataStore.data.first()
        val access = prefs[KEY_ACCESS].orEmpty()
        val refresh = prefs[KEY_REFRESH].orEmpty()
        val expiresAt = prefs[KEY_EXPIRES_AT] ?: 0L
        if (access.isBlank()) throw IllegalStateException("Cuenta de Spotify no conectada.")

        if (System.currentTimeMillis() + 60_000L < expiresAt) {
            return@withContext access
        }
        if (refresh.isBlank()) return@withContext access

        val clientId = SecretsConfig.spotifyClientId
        if (clientId.isBlank()) return@withContext access

        val form = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "refresh_token")
            .add("refresh_token", refresh)
            .build()

        val req = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .post(form)
            .build()

        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("No se pudo renovar la sesión de Spotify (HTTP ${res.code}). Reconecta tu cuenta.")
            }
            val json = JSONObject(raw)
            val newAccess = json.getString("access_token")
            val newRefresh = json.optString("refresh_token", refresh)
            val expiresIn = json.optLong("expires_in", 3600L)
            context.spotifyDataStore.edit { editPrefs ->
                editPrefs[KEY_ACCESS] = newAccess
                editPrefs[KEY_REFRESH] = newRefresh
                editPrefs[KEY_EXPIRES_AT] = System.currentTimeMillis() + (expiresIn * 1000L)
            }
            newAccess
        }
    }

    private suspend fun apiGet(path: String): JSONObject = withContext(Dispatchers.IO) {
        val token = getValidAccessToken()
        val req = Request.Builder()
            .url("https://api.spotify.com/v1$path")
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        httpClient.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (res.code == 204) return@withContext JSONObject()
            if (!res.isSuccessful) {
                throw IllegalStateException("Spotify API HTTP ${res.code}: ${extractSpotifyError(raw)}")
            }
            if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    suspend fun getCurrentUser(): SpotifyUserProfile {
        val json = apiGet("/me")
        val imgs = json.optJSONArray("images")
        val imgUrl = imgs?.optJSONObject(0)?.optString("url", "").orEmpty()
        return SpotifyUserProfile(
            id = json.optString("id", ""),
            displayName = json.optString("display_name", "Usuario Spotify"),
            product = json.optString("product", "free"),
            avatarUrl = imgUrl
        )
    }

    suspend fun getUserPlaylists(): List<SpotifyPlaylistItem> {
        val json = apiGet("/me/playlists?limit=20")
        val items = json.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val obj = items.optJSONObject(idx) ?: return@mapNotNull null
            val imgs = obj.optJSONArray("images")
            SpotifyPlaylistItem(
                id = obj.optString("id", ""),
                name = obj.optString("name", "Playlist"),
                owner = obj.optJSONObject("owner")?.optString("display_name", "") ?: "",
                trackCount = obj.optJSONObject("tracks")?.optInt("total", 0) ?: 0,
                imageUrl = imgs?.optJSONObject(0)?.optString("url", "").orEmpty(),
                uri = obj.optString("uri", "")
            )
        }
    }

    suspend fun getSavedTracks(): List<SpotifyTrackItem> {
        val json = apiGet("/me/tracks?limit=25")
        val items = json.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val track = items.optJSONObject(idx)?.optJSONObject("track") ?: return@mapNotNull null
            parseTrack(track, saved = true)
        }
    }

    suspend fun getSavedAlbums(): List<SpotifyAlbumItem> {
        val json = apiGet("/me/albums?limit=20")
        val items = json.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val album = items.optJSONObject(idx)?.optJSONObject("album") ?: return@mapNotNull null
            val artists = album.optJSONArray("artists")
            val artistName = (0 until (artists?.length() ?: 0)).joinToString(", ") {
                artists?.optJSONObject(it)?.optString("name", "").orEmpty()
            }
            SpotifyAlbumItem(
                id = album.optString("id", ""),
                name = album.optString("name", ""),
                artist = artistName,
                imageUrl = album.optJSONArray("images")?.optJSONObject(0)?.optString("url", "").orEmpty(),
                uri = album.optString("uri", "")
            )
        }
    }

    suspend fun getFollowedArtists(): List<SpotifyArtistItem> {
        val json = apiGet("/me/following?type=artist&limit=20")
        val items = json.optJSONObject("artists")?.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val a = items.optJSONObject(idx) ?: return@mapNotNull null
            val genresArr = a.optJSONArray("genres")
            val genres = (0 until minOf(2, genresArr?.length() ?: 0)).joinToString(" · ") {
                genresArr?.optString(it, "").orEmpty()
            }
            SpotifyArtistItem(
                id = a.optString("id", ""),
                name = a.optString("name", ""),
                genres = genres,
                imageUrl = a.optJSONArray("images")?.optJSONObject(0)?.optString("url", "").orEmpty(),
                uri = a.optString("uri", "")
            )
        }
    }

    suspend fun getRecentlyPlayed(): List<SpotifyTrackItem> {
        val json = apiGet("/me/player/recently-played?limit=20")
        val items = json.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val track = items.optJSONObject(idx)?.optJSONObject("track") ?: return@mapNotNull null
            parseTrack(track, saved = false)
        }
    }

    suspend fun searchTracks(query: String): List<SpotifyTrackItem> {
        val encoded = Uri.encode(query)
        val json = apiGet("/search?q=$encoded&type=track&limit=20")
        val items = json.optJSONObject("tracks")?.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val track = items.optJSONObject(idx) ?: return@mapNotNull null
            parseTrack(track, saved = false)
        }
    }

    suspend fun getAvailableDevices(): List<SpotifyDevice> {
        val json = apiGet("/me/player/devices")
        val arr = json.optJSONArray("devices") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val d = arr.optJSONObject(idx) ?: return@mapNotNull null
            SpotifyDevice(
                id = d.optString("id", ""),
                name = d.optString("name", "Dispositivo Spotify"),
                type = d.optString("type", "Speaker"),
                active = d.optBoolean("is_active", false)
            )
        }
    }

    suspend fun getPlaybackState(): SpotifyPlaybackState? {
        val token = getValidAccessToken()
        // Playback State already uses the scope granted to existing sessions and includes device information.
        // Never substitute the recently-played list for this live snapshot.
        val request = Request.Builder().url("https://api.spotify.com/v1/me/player")
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        return suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { result ->
                        if (!continuation.isActive) return
                        val parsed = runCatching {
                            when (result.code) {
                                204 -> null
                                429 -> throw SpotifyPlaybackRateLimit(SpotifyPlaybackWire.retryDelayMs(result.header("Retry-After")))
                                401, 403 -> throw IllegalStateException("Spotify no autorizó leer el reproductor. Reconecta tu cuenta en Music.")
                                else -> {
                                    if (!result.isSuccessful) throw IOException("No se pudo consultar la reproducción de Spotify (HTTP ${result.code}).")
                                    val raw = result.body?.string().orEmpty()
                                    if (raw.isBlank()) throw IOException("Spotify devolvió un estado de reproducción vacío.")
                                    SpotifyPlaybackWire.parse(JSONObject(raw))
                                }
                            }
                        }
                        if (continuation.isActive) continuation.resumeWith(parsed)
                    }
                }
            })
        }
    }

    suspend fun playUri(uri: String?, deviceId: String? = null): SpotifyActionResult {
        val query = if (!deviceId.isNullOrBlank()) "?device_id=$deviceId" else ""
        val bodyJson = if (!uri.isNullOrBlank()) {
            if (uri.startsWith("spotify:track:")) {
                JSONObject().put("uris", JSONArray().put(uri)).toString()
            } else {
                JSONObject().put("context_uri", uri).toString()
            }
        } else ""
        return executePlayerCommand("PUT", "/me/player/play$query", bodyJson)
    }

    suspend fun pausePlayback(): SpotifyActionResult =
        executePlayerCommand("PUT", "/me/player/pause", "")

    suspend fun nextTrack(): SpotifyActionResult =
        executePlayerCommand("POST", "/me/player/next", "")

    suspend fun previousTrack(): SpotifyActionResult =
        executePlayerCommand("POST", "/me/player/previous", "")

    suspend fun toggleSaveTrack(trackId: String, currentlySaved: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val token = getValidAccessToken()
            val body = JSONObject().put("ids", JSONArray().put(trackId)).toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/me/tracks")
                .addHeader("Authorization", "Bearer $token")
                .method(if (currentlySaved) "DELETE" else "PUT", body)
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    throw IllegalStateException("Spotify HTTP ${res.code}")
                }
            }
            !currentlySaved
        }
    }

    private suspend fun executePlayerCommand(
        method: String,
        path: String,
        bodyStr: String
    ): SpotifyActionResult = withContext(Dispatchers.IO) {
        try {
            val token = getValidAccessToken()
            val body = bodyStr.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url("https://api.spotify.com/v1$path")
                .addHeader("Authorization", "Bearer $token")
                .method(method, if (method == "POST" && bodyStr.isEmpty()) "".toRequestBody(null) else body)
                .build()
            httpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                when (res.code) {
                    200, 202, 204 -> SpotifyActionResult.Success
                    403 -> SpotifyActionResult.Blocked(
                        "Spotify rechazó el control de reproducción (HTTP 403): se requiere cuenta Spotify Premium o permiso en modo desarrollo."
                    )
                    404 -> SpotifyActionResult.Blocked(
                        "No se encontró ningún dispositivo Spotify activo. Abre la app oficial de Spotify en este teléfono o en otro dispositivo conectado."
                    )
                    else -> SpotifyActionResult.Error("Spotify HTTP ${res.code}: ${extractSpotifyError(raw)}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpotifyActionResult.Error(e.localizedMessage ?: "Error de conexión con Spotify.")
        }
    }

    private fun parseTrack(track: JSONObject, saved: Boolean): SpotifyTrackItem =
        SpotifyPlaybackWire.track(track, saved)

    private fun extractSpotifyError(raw: String): String {
        return runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message") ?: raw.take(180)
        }.getOrDefault(raw.take(180))
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(64)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
