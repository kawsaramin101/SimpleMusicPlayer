package com.kerneltweakers.simplemusicplayer

import com.kerneltweakers.simplemusicplayer.data.local.PlaylistStorage
import com.kerneltweakers.simplemusicplayer.data.model.Playlist
import com.kerneltweakers.simplemusicplayer.data.repository.PlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistRepositoryTest {

    private class InMemoryPlaylistStorage : PlaylistStorage {
        var saved: List<Playlist> = emptyList()
        override fun load(): List<Playlist> = saved
        override fun save(playlists: List<Playlist>) {
            saved = playlists
        }
    }

    @Test
    fun createRenameAddRemoveAndDeletePlaylist() = runBlocking {
        var clock = 1_000L
        val storage = InMemoryPlaylistStorage()
        val repository = PlaylistRepository(
            storage = storage,
            ioDispatcher = Dispatchers.Unconfined,
            nowEpochSec = { ++clock },
        )

        repository.loadInitial()
        assertTrue(repository.playlists.value.isEmpty())

        val created = repository.createPlaylist("Late Night Drive", initialSongId = 10L)
        assertNotNull(created)
        assertEquals(1, repository.playlists.value.size)
        assertEquals(listOf(10L), repository.playlists.value.first().songIds)

        // Adding duplicate song returns false
        assertFalse(repository.addSongToPlaylist(created!!.id, 10L))
        // Adding new song returns true
        assertTrue(repository.addSongToPlaylist(created.id, 20L))
        assertEquals(listOf(10L, 20L), repository.playlists.value.first().songIds)

        // Batch adding skips duplicates and preserves order of new tracks
        val addedCount = repository.addSongsToPlaylist(created.id, listOf(20L, 30L, 40L, 30L))
        assertEquals(2, addedCount)
        assertEquals(listOf(10L, 20L, 30L, 40L), repository.playlists.value.first().songIds)

        // Reordering updates order and preserves unlisted/hidden IDs
        repository.reorderSongsInPlaylist(created.id, listOf(40L, 10L, 30L))
        assertEquals(listOf(40L, 10L, 30L, 20L), repository.playlists.value.first().songIds)
        assertEquals(listOf(40L, 10L, 30L, 20L), storage.saved.first().songIds)

        // Rename persists
        repository.renamePlaylist(created.id, "Night Vibes")
        assertEquals("Night Vibes", repository.playlists.value.first().name)
        assertEquals("Night Vibes", storage.saved.first().name)

        // Remove song
        repository.removeSongFromPlaylist(created.id, 10L)
        assertEquals(listOf(40L, 30L, 20L), repository.playlists.value.first().songIds)

        // Remove song across all playlists (used when permanently deleting a track)
        val second = repository.createPlaylist("Gym", initialSongId = 30L)!!
        repository.removeSongFromAllPlaylists(30L)
        val byId = repository.playlists.value.associateBy { it.id }
        assertEquals(listOf(40L, 20L), byId[created.id]?.songIds)
        assertTrue(byId[second.id]?.songIds?.isEmpty() == true)

        // Delete playlists
        repository.deletePlaylist(second.id)
        repository.deletePlaylist(created.id)
        assertTrue(repository.playlists.value.isEmpty())
        assertTrue(storage.saved.isEmpty())
    }
}
