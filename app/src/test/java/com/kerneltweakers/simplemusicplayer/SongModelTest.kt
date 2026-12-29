package com.kerneltweakers.simplemusicplayer

import com.kerneltweakers.simplemusicplayer.data.model.Playlist
import com.kerneltweakers.simplemusicplayer.data.model.Song
import com.kerneltweakers.simplemusicplayer.data.model.SongSortOption
import com.kerneltweakers.simplemusicplayer.data.model.sortedByOption
import com.kerneltweakers.simplemusicplayer.ui.state.MusicPlayerUiState
import com.kerneltweakers.simplemusicplayer.ui.state.filterPlaylists
import com.kerneltweakers.simplemusicplayer.ui.state.filterSongs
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

    @Test
    fun filterSongsMatchesTitleArtistAndAlbumCaseInsensitively() {
        assertEquals(listOf(1L, 2L, 3L), filterSongs(sampleSongs, "  ").map { it.id })
        assertEquals(listOf(2L), filterSongs(sampleSongs, "ALP").map { it.id })
        assertEquals(listOf(1L), filterSongs(sampleSongs, "zara").map { it.id })
        assertEquals(listOf(3L), filterSongs(sampleSongs, "forest").map { it.id })
    }

    @Test
    fun filterPlaylistsMatchesNameCaseInsensitively() {
        val playlists = listOf(
            Playlist(1L, "Late Night Drive", emptyList(), 10L),
            Playlist(2L, "Focus Flow", emptyList(), 20L),
        )
        assertEquals(listOf(1L, 2L), filterPlaylists(playlists, "").map { it.id })
        assertEquals(listOf(1L), filterPlaylists(playlists, "night").map { it.id })
    }

    @Test
    fun songFormatsFileSizeAndAudioFormat() {
        val song = Song(
            id = 10L,
            title = "Demo",
            artist = "Artist",
            album = "Album",
            durationMs = 60_000L,
            dateAddedEpochSec = 1_700_000_000L,
            displayName = "demo_track.mp3",
            sizeBytes = 5L * 1024L * 1024L,
            mimeType = "audio/mpeg",
        )
        assertEquals("5.00 MB", song.formattedFileSize())
        assertEquals("MP3 (audio/mpeg)", song.formattedFormat())

        val smallSong = song.copy(displayName = "", sizeBytes = 512L * 1024L, mimeType = "")
        assertEquals("512 KB", smallSong.formattedFileSize())
        assertEquals("Unknown", smallSong.formattedFormat())
    }
}
