package com.kerneltweakers.simplemusicplayer.data.repository

import com.kerneltweakers.simplemusicplayer.data.local.PlaylistStorage
import com.kerneltweakers.simplemusicplayer.data.model.Playlist
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PlaylistRepository(
    private val storage: PlaylistStorage,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val mutex = Mutex()
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    suspend fun loadInitial() {
        val loaded = withContext(ioDispatcher) { storage.load() }
        _playlists.value = loaded.sortedByDescending { it.updatedAtEpochSec }
    }

    suspend fun createPlaylist(name: String, initialSongId: Long? = null): Playlist? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return mutate { current ->
            val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            val created = Playlist(
                id = nextId,
                name = trimmed,
                songIds = if (initialSongId != null) listOf(initialSongId) else emptyList(),
                updatedAtEpochSec = nowEpochSec(),
            )
            created to (listOf(created) + current)
        }
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        mutate { current ->
            val updated = current.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(name = trimmed, updatedAtEpochSec = nowEpochSec())
                } else {
                    playlist
                }
            }
            Unit to updated
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        mutate { current ->
            Unit to current.filterNot { it.id == playlistId }
        }
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long): Boolean {
        return addSongsToPlaylist(playlistId, listOf(songId)) > 0
    }

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>): Int {
        if (songIds.isEmpty()) return 0
        return mutate { current ->
            var addedCount = 0
            val updated = current.map { playlist ->
                if (playlist.id == playlistId) {
                    val existing = playlist.songIds.toHashSet()
                    val toAdd = songIds.distinct().filter { it !in existing }
                    if (toAdd.isEmpty()) {
                        playlist
                    } else {
                        addedCount = toAdd.size
                        playlist.copy(
                            songIds = playlist.songIds + toAdd,
                            updatedAtEpochSec = nowEpochSec(),
                        )
                    }
                } else {
                    playlist
                }
            }
            addedCount to updated
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        mutate { current ->
            val updated = current.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(
                        songIds = playlist.songIds.filterNot { it == songId },
                        updatedAtEpochSec = nowEpochSec(),
                    )
                } else {
                    playlist
                }
            }
            Unit to updated
        }
    }

    suspend fun reorderSongsInPlaylist(playlistId: Long, orderedSongIds: List<Long>) {
        if (orderedSongIds.isEmpty()) return
        mutate { current ->
            val updated = current.map { playlist ->
                if (playlist.id == playlistId) {
                    val existingSet = playlist.songIds.toHashSet()
                    val validOrdered = orderedSongIds.distinct().filter { it in existingSet }
                    val validSet = validOrdered.toHashSet()
                    // Preserve any hidden/unlisted song IDs so reordering never loses them
                    val remaining = playlist.songIds.filter { it !in validSet }
                    val finalOrder = validOrdered + remaining
                    if (finalOrder == playlist.songIds) {
                        playlist
                    } else {
                        playlist.copy(
                            songIds = finalOrder,
                            updatedAtEpochSec = nowEpochSec(),
                        )
                    }
                } else {
                    playlist
                }
            }
            Unit to updated
        }
    }

    suspend fun removeSongFromAllPlaylists(songId: Long) {
        mutate { current ->
            val updated = current.map { playlist ->
                if (songId in playlist.songIds) {
                    playlist.copy(
                        songIds = playlist.songIds.filterNot { it == songId },
                        updatedAtEpochSec = nowEpochSec(),
                    )
                } else {
                    playlist
                }
            }
            Unit to updated
        }
    }

    private suspend fun <T> mutate(
        transform: (List<Playlist>) -> Pair<T, List<Playlist>>,
    ): T = mutex.withLock {
        val (result, updated) = transform(_playlists.value)
        val sorted = updated.sortedByDescending { it.updatedAtEpochSec }
        _playlists.value = sorted
        withContext(ioDispatcher) {
            storage.save(sorted)
        }
        result
    }
}
