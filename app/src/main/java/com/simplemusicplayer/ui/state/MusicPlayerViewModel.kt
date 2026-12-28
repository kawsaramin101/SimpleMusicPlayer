package com.simplemusicplayer.ui.state

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.simplemusicplayer.data.model.Playlist
import com.simplemusicplayer.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class MusicPlayerUiState(
    val songs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val progressFraction: Float = 0.28f,
    val isPlayerExpanded: Boolean = false,
)

class MusicPlayerViewModel : ViewModel() {

    private val initialSongs = sampleSongs().sortedByDescending { it.dateAddedEpochSec }

    private val _uiState = MutableStateFlow(
        MusicPlayerUiState(
            songs = initialSongs,
            playlists = samplePlaylists(),
            currentSong = initialSongs.firstOrNull(),
            isPlaying = false,
        )
    )
    val uiState: StateFlow<MusicPlayerUiState> = _uiState.asStateFlow()

    fun selectSong(song: Song) {
        _uiState.update { state ->
            state.copy(
                currentSong = song,
                isPlaying = true,
                progressFraction = 0f,
            )
        }
    }

    fun togglePlayPause() {
        _uiState.update { state ->
            if (state.currentSong == null && state.songs.isNotEmpty()) {
                state.copy(currentSong = state.songs.first(), isPlaying = true)
            } else {
                state.copy(isPlaying = !state.isPlaying)
            }
        }
    }

    fun skipNext() {
        _uiState.update { state ->
            val songs = state.songs
            if (songs.isEmpty()) return@update state
            val currentIndex = songs.indexOfFirst { it.id == state.currentSong?.id }
            val nextIndex = if (currentIndex == -1) 0 else (currentIndex + 1) % songs.size
            state.copy(
                currentSong = songs[nextIndex],
                isPlaying = true,
                progressFraction = 0f,
            )
        }
    }

    fun skipPrevious() {
        _uiState.update { state ->
            val songs = state.songs
            if (songs.isEmpty()) return@update state
            val currentIndex = songs.indexOfFirst { it.id == state.currentSong?.id }
            val prevIndex = if (currentIndex <= 0) songs.lastIndex else currentIndex - 1
            state.copy(
                currentSong = songs[prevIndex],
                isPlaying = true,
                progressFraction = 0f,
            )
        }
    }

    fun seekTo(fraction: Float) {
        _uiState.update { it.copy(progressFraction = fraction.coerceIn(0f, 1f)) }
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isPlayerExpanded = expanded) }
    }

    private fun sampleSongs(): List<Song> = listOf(
        Song(
            id = 1L,
            title = "Midnight Skyline",
            artist = "Nova Echo",
            album = "Neon Drift",
            durationMs = 214_000L,
            dateAddedEpochSec = 1_767_000_000L,
        ),
        Song(
            id = 2L,
            title = "Velvet Horizon",
            artist = "Luna Park",
            album = "Afterglow",
            durationMs = 198_000L,
            dateAddedEpochSec = 1_766_900_000L,
        ),
        Song(
            id = 3L,
            title = "Sunlit Courtyard",
            artist = "Kairo",
            album = "Warm Static",
            durationMs = 242_000L,
            dateAddedEpochSec = 1_766_800_000L,
        ),
        Song(
            id = 4L,
            title = "Paper Planes & Rain",
            artist = "Mira Sol",
            album = "Quiet Mornings",
            durationMs = 185_000L,
            dateAddedEpochSec = 1_766_700_000L,
        ),
        Song(
            id = 5L,
            title = "Electric Bloom",
            artist = "Sora Waves",
            album = "Chromatic",
            durationMs = 231_000L,
            dateAddedEpochSec = 1_766_600_000L,
        ),
    )

    private fun samplePlaylists(): List<Playlist> = listOf(
        Playlist(id = 1L, name = "Recently Added", songCount = 5, updatedAtEpochSec = 1_767_000_000L),
        Playlist(id = 2L, name = "Late Night Drive", songCount = 12, updatedAtEpochSec = 1_766_500_000L),
        Playlist(id = 3L, name = "Focus Flow", songCount = 8, updatedAtEpochSec = 1_766_200_000L),
    )
}
