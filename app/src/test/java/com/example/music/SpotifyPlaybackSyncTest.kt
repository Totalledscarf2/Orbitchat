package com.example.music

import com.example.core.network.SpotifyPlaybackState
import com.example.core.network.SpotifyPlaybackWire
import com.example.core.network.SpotifyTrackItem
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class SpotifyPlaybackSyncTest {
    private fun state(id: String, changed: Long, playing: Boolean = true, progress: Long = 2000L): SpotifyPlaybackState =
        SpotifyPlaybackState(
            isPlaying = playing,
            track = SpotifyTrackItem(id, "Song $id", "Artist", "Album", "", "spotify:track:$id", 200_000),
            progressMs = progress,
            changedAtMs = changed
        )

    @Test
    fun skipWaitsOutTheOldTrackAndShowsWhatSpotifyActuallyPlays() = runTest {
        val before = state("a", 10_000L)
        val samples = listOf(before, null, state("outdated", 9_000L), state("b", 12_000L)).iterator()
        var reads = 0
        val result = confirmSpotifyPlayback(before, SpotifyPlaybackTarget.TrackChanged,
            read = { reads++; samples.next() }, pause = {})
        assertEquals("b", result?.track?.id)
        assertEquals(4, reads)
    }

    @Test
    fun pauseWaitsForSpotifyToConfirmIt() = runTest {
        val before = state("a", 10_000L)
        val samples = listOf(before, state("a", 12_000L, false)).iterator()
        val result = confirmSpotifyPlayback(before, SpotifyPlaybackTarget.Playing(false),
            read = { samples.next() }, pause = {})
        assertEquals(false, result?.isPlaying)
        assertEquals("a", result?.track?.id)
    }

    @Test
    fun requestedTrackRecognizesSpotifyRelinking() = runTest {
        val before = state("a", 10_000L)
        val new = state("market-copy", 12_000L).let {
            it.copy(track = it.track?.copy(linkedFromUri = "spotify:track:requested"))
        }
        val result = confirmSpotifyPlayback(before, SpotifyPlaybackTarget.Track("spotify:track:requested"),
            read = { new }, pause = {})
        assertEquals("market-copy", result?.track?.id)
    }

    @Test
    fun emptyLiveStateNeverTurnsRecentHistoryIntoPlayback() {
        assertNull(SpotifyPlaybackWire.parse(JSONObject()))
        assertNull(SpotifyPlaybackWire.parse(JSONObject("""{"currently_playing_type":"ad","item":{"name":"ad"}}""")))
        assertNull(mostRecentPlayback(state("old", 1L), null))
    }

    @Test
    fun parserUsesTheLiveItemWithItsTimestampAndPauseFlag() {
        val response = JSONObject("""
            {"timestamp":1000,"is_playing":false,"progress_ms":800,"item":{"id":"live","uri":"spotify:track:live","name":"Now",
            "artists":[{"name":"Artist"}],"duration_ms":12000},"device":{"id":"device","name":"Phone"},
            "recently_played":[{"track":{"id":"old","name":"Before"}}]}
        """.trimIndent())
        val result = SpotifyPlaybackWire.parse(response)
        assertEquals("live", result?.track?.id)
        assertEquals(1000L, result?.changedAtMs)
        assertEquals("Phone", result?.activeDeviceName)
        assertEquals(false, result?.isPlaying)
        assertEquals(9_000L, SpotifyPlaybackWire.retryDelayMs("9"))
        assertTrue(SpotifyPlaybackWire.retryDelayMs(null) >= 1_000L)
    }
}
