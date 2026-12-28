package com.simplemusicplayer

import com.simplemusicplayer.ui.state.MusicPlayerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPlayerViewModelTest {

    @Test
    fun songsAreSortedNewestFirst() {
        val viewModel = MusicPlayerViewModel()
        val timestamps = viewModel.uiState.value.songs.map { it.dateAddedEpochSec }
        assertEquals(timestamps.sortedDescending(), timestamps)
    }

    @Test
    fun togglePlayPauseUpdatesState() {
        val viewModel = MusicPlayerViewModel()
        assertFalse(viewModel.uiState.value.isPlaying)

        viewModel.togglePlayPause()
        assertTrue(viewModel.uiState.value.isPlaying)

        viewModel.togglePlayPause()
        assertFalse(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun skipNextAndPreviousCycleThroughSongs() {
        val viewModel = MusicPlayerViewModel()
        val firstSong = viewModel.uiState.value.songs.first()
        val secondSong = viewModel.uiState.value.songs[1]

        viewModel.skipNext()
        assertEquals(secondSong.id, viewModel.uiState.value.currentSong?.id)

        viewModel.skipPrevious()
        assertEquals(firstSong.id, viewModel.uiState.value.currentSong?.id)
    }
}
