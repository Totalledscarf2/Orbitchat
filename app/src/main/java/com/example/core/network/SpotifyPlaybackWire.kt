package com.example.core.network

import java.io.IOException
import org.json.JSONObject

internal class SpotifyPlaybackRateLimit(val retryAfterMs: Long) : IOException("Spotify pidió esperar antes de consultar la reproducción.")

internal object SpotifyPlaybackWire {
    fun retryDelayMs(retryAfter: String?): Long =
        retryAfter?.trim()?.toLongOrNull()?.coerceIn(1L, Long.MAX_VALUE / 1000L)?.times(1000L) ?: 30_000L

    fun parse(json: JSONObject): SpotifyPlaybackState? {
        val type = json.optString("currently_playing_type").takeUnless { it == "null" }.orEmpty()
        if (type == "ad" || type == "unknown") return null
        val item = json.optJSONObject("item") ?: return null
        val title = item.optString("name", "").takeUnless { it == "null" }.orEmpty()
        if (title.isBlank()) return null
        val track = track(item, saved = false)
        val device = json.optJSONObject("device")
        return SpotifyPlaybackState(
            isPlaying = json.optBoolean("is_playing", false),
            track = track,
            progressMs = json.optLong("progress_ms", 0L).coerceAtLeast(0L),
            durationMs = track.durationMs,
            activeDeviceName = device?.optString("name", "").orEmpty(),
            activeDeviceId = device?.optString("id", "").orEmpty(),
            changedAtMs = json.optLong("timestamp", 0L).coerceAtLeast(0L)
        )
    }

    fun track(track: JSONObject, saved: Boolean): SpotifyTrackItem {
        val artists = track.optJSONArray("artists")
        val artistName = (0 until (artists?.length() ?: 0)).joinToString(", ") {
            artists?.optJSONObject(it)?.optString("name", "").orEmpty()
        }
        val album = track.optJSONObject("album")
        val show = track.optJSONObject("show")
        val art = album?.optJSONArray("images") ?: track.optJSONArray("images") ?: show?.optJSONArray("images")
        return SpotifyTrackItem(
            id = track.optString("id", ""),
            title = track.optString("name", "Sin título"),
            artist = artistName.ifBlank { show?.optString("publisher", "").orEmpty().ifBlank { "Artista desconocido" } },
            album = album?.optString("name", "") ?: show?.optString("name", "").orEmpty(),
            imageUrl = art?.optJSONObject(0)?.optString("url", "").orEmpty(),
            uri = track.optString("uri", ""),
            durationMs = track.optLong("duration_ms", 0L).coerceAtLeast(0L),
            saved = saved,
            linkedFromUri = track.optJSONObject("linked_from")?.optString("uri", "").orEmpty()
        )
    }
}
