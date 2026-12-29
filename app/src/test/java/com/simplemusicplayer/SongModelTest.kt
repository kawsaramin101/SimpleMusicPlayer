package com.simplemusicplayer

import com.simplemusicplayer.data.model.Playlist
import com.simplemusicplayer.data.model.Song
import com.simplemusicplayer.data.model.SongSortOption
import com.simplemusicplayer.data.model.sortedByOption
import com.simplemusicplayer.ui.state.MusicPlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class SongModelTest {

    private val sampleSongs = listOf(
        Song(1L, "Beta", "Zara", "Sky", durationMs = 200_000L, dateAddedEpochSec = 100L),
        Song(2L, "alpha", "Maya", "Ocean", durationMs = 120_000L, dateAddedEpochSec = 300L),
        Song(3L, "Gamma", "Alex", "Forest", durationMs = 310_000L, dateAddedEpochSec = 200L),
    )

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

    @Test
    fun defaultSortOptionIsNewestFirst() {
        assertEquals(SongSortOption.NEWEST_FIRST, SongSortOption.DEFAULT)
        assertEquals(SongSortOption.NEWEST_FIRST, SongSortOption.fromNameOrDefault(null))
        assertEquals(SongSortOption.NEWEST_FIRST, SongSortOption.fromNameOrDefault("UNKNOWN"))
    }

    @Test
    fun allSortOptionsProduceExpectedOrder() {
        assertEquals(
            listOf(2L, 3L, 1L),
            sampleSongs.sortedByOption(SongSortOption.NEWEST_FIRST).map { it.id },
        )
        assertEquals(
            listOf(1L, 3L, 2L),
            sampleSongs.sortedByOption(SongSortOption.OLDEST_FIRST).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            sampleSongs.sortedByOption(SongSortOption.TITLE_ASC).map { it.id },
        )
        assertEquals(
            listOf(3L, 1L, 2L),
            sampleSongs.sortedByOption(SongSortOption.TITLE_DESC).map { it.id },
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            sampleSongs.sortedByOption(SongSortOption.ARTIST_ASC).map { it.id },
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            sampleSongs.sortedByOption(SongSortOption.ALBUM_ASC).map { it.id },
        )
        assertEquals(
            listOf(3L, 1L, 2L),
            sampleSongs.sortedByOption(SongSortOption.DURATION_DESC).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            sampleSongs.sortedByOption(SongSortOption.DURATION_ASC).map { it.id },
        )
    }
}
