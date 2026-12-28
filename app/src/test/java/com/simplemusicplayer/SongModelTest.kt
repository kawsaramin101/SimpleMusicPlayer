package com.simplemusicplayer

import com.simplemusicplayer.data.model.Song
import com.simplemusicplayer.ui.state.MusicPlayerUiState
import com.simplemusicplayer.data.model.Playlist
import org.junit.Assert.assertEquals
import org.junit.Test

class SongModelTest {

    @Test
    fun formattedDurationHandlesMinutesAndSeconds() {
        val song = Song(
            id = 1L,
            title = "Track",
            artist = "Artist",
            album = "Album",
            durationMs = 185_000L,
            dateAddedEpochSec = 1_700_000_000L,
        )
        assertEquals("3:05", song.formattedDuration())
    }

    @Test
    fun songsForPlaylistPreservesPlaylistOrderAndSkipsMissingIds() {
        val s1 = Song(1L, "A", "Art", "Alb", 100_000L, 10L)
        val s2 = Song(2L, "B", "Art", "Alb", 120_000L, 20L)
        val playlist = Playlist(1L, "Mix", songIds = listOf(2L, 999L, 1L), updatedAtEpochSec = 30L)
        val state = MusicPlayerUiState(songs = listOf(s2, s1), playlists = listOf(playlist))

        assertEquals(listOf(s2, s1), state.songsForPlaylist(playlist))
    }
}
