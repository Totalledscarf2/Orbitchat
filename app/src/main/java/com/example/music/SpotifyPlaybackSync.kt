package com.example.music

import com.example.core.network.SpotifyPlaybackState
import com.example.core.network.SpotifyTrackItem
import kotlinx.coroutines.delay

internal sealed interface SpotifyPlaybackTarget {
    data class Track(val uri: String) : SpotifyPlaybackTarget
    data class Playing(val value: Boolean) : SpotifyPlaybackTarget
    data object TrackChanged : SpotifyPlaybackTarget
    data object ContextStarted : SpotifyPlaybackTarget
}

private fun SpotifyTrackItem.identity(): String = uri.ifBlank { id.ifBlank { "$title|$artist|$durationMs" } }

internal fun mostRecentPlayback(previous: SpotifyPlaybackState?, observed: SpotifyPlaybackState?): SpotifyPlaybackState? {
    if (previous == null || observed == null) return observed
    return if (observed.changedAtMs > 0L && previous.changedAtMs > observed.changedAtMs) previous else observed
}

internal fun SpotifyPlaybackTarget.matches(before: SpotifyPlaybackState?, snapshot: SpotifyPlaybackState?): Boolean {
    val track = snapshot?.track ?: return false
    return when (this) {
        is SpotifyPlaybackTarget.Track -> track.uri == uri || track.linkedFromUri == uri ||
            (uri.startsWith("spotify:track:") && track.id.isNotBlank() && track.id == uri.substringAfterLast(':'))
        is SpotifyPlaybackTarget.Playing -> snapshot.isPlaying == value
        SpotifyPlaybackTarget.TrackChanged -> track.identity() != before?.track?.identity() ||
            (snapshot.changedAtMs > (before?.changedAtMs ?: 0L) && (before?.progressMs ?: 0L) > snapshot.progressMs + 500L)
        SpotifyPlaybackTarget.ContextStarted -> snapshot.isPlaying &&
            (before?.isPlaying != true || track.identity() != before.track?.identity() || snapshot.changedAtMs > before.changedAtMs)
    }
}

internal suspend fun confirmSpotifyPlayback(
    before: SpotifyPlaybackState?,
    target: SpotifyPlaybackTarget,
    read: suspend () -> SpotifyPlaybackState?,
    pause: suspend (Long) -> Unit = { delay(it) }
): SpotifyPlaybackState? {
    var latest = before
    var lastNonEmpty = before
    // Acknowledge the command separately from its eventual observable effect in Spotify Connect.
    for (wait in listOf(180L, 350L, 650L, 1000L, 1250L)) {
        pause(wait)
        val sample = read()
        latest = if (sample == null) null else mostRecentPlayback(lastNonEmpty, sample)
        if (latest != null) lastNonEmpty = latest
        if (target.matches(before, latest)) return latest
    }
    return latest
}
