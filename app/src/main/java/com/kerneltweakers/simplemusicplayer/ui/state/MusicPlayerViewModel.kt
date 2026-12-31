package com.kerneltweakers.simplemusicplayer.ui.state

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kerneltweakers.simplemusicplayer.SimpleMusicApp
import com.kerneltweakers.simplemusicplayer.data.model.Playlist
import com.kerneltweakers.simplemusicplayer.data.model.Song
import com.kerneltweakers.simplemusicplayer.data.model.SongSortOption
import com.kerneltweakers.simplemusicplayer.data.model.sortedByOption
import com.kerneltweakers.simplemusicplayer.playback.PlaybackState
import com.kerneltweakers.simplemusicplayer.playback.RepeatMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MusicPlayerUiState(
    val hasAudioPermission: Boolean = false,
    val isLoadingSongs: Boolean = false,
    val allSongs: List<Song> = emptyList(),
    val songs: List<Song> = emptyList(),
    val hiddenSongs: List<Song> = emptyList(),
    val sortOption: SongSortOption = SongSortOption.DEFAULT,
    val allPlaylists: List<Playlist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val selectedPlaylistId: Long? = null,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val progressFraction: Float = 0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isPlayerExpanded: Boolean = false,
    val songPendingOptions: Song? = null,
    val songPendingDetails: Song? = null,
    val songPendingDeleteConfirm: Song? = null,
    val showHiddenSongsSheet: Boolean = false,
    val lastHiddenSongId: Long? = null,
    val songPendingPlaylistAdd: Song? = null,
    val playlistPendingSongPickerId: Long? = null,
    val playlistPendingRename: Playlist? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val snackbarMessage: String? = null,
) {
    val selectedPlaylist: Playlist?
        get() = selectedPlaylistId?.let { id -> allPlaylists.firstOrNull { it.id == id } }

    val playlistPendingSongPicker: Playlist?
        get() = playlistPendingSongPickerId?.let { id -> allPlaylists.firstOrNull { it.id == id } }

    fun songsForPlaylist(playlist: Playlist): List<Song> {
        val library = allSongs.ifEmpty { songs }
        if (playlist.songIds.isEmpty() || library.isEmpty()) return emptyList()
        val byId = library.associateBy { it.id }
        return playlist.songIds.mapNotNull { byId[it] }
    }
}

fun filterSongs(songs: List<Song>, query: String): List<Song> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return songs
    return songs.filter { song ->
        song.title.contains(trimmed, ignoreCase = true) ||
            song.artist.contains(trimmed, ignoreCase = true) ||
            song.album.contains(trimmed, ignoreCase = true)
    }
}

fun filterPlaylists(playlists: List<Playlist>, query: String): List<Playlist> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return playlists
    return playlists.filter { playlist ->
        playlist.name.contains(trimmed, ignoreCase = true)
    }
}

private data class LocalUiOverlayState(
    val hasAudioPermission: Boolean = false,
    val isLoadingSongs: Boolean = false,
    val sortOption: SongSortOption = SongSortOption.DEFAULT,
    val hiddenSongIds: Set<Long> = emptySet(),
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val selectedPlaylistId: Long? = null,
    val isPlayerExpanded: Boolean = false,
    val songPendingOptions: Song? = null,
    val songPendingDetails: Song? = null,
    val songPendingDeleteConfirm: Song? = null,
    val showHiddenSongsSheet: Boolean = false,
    val lastHiddenSongId: Long? = null,
    val songPendingPlaylistAdd: Song? = null,
    val playlistPendingSongPickerId: Long? = null,
    val playlistPendingRename: Playlist? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val snackbarMessage: String? = null,
    val fallbackCurrentSong: Song? = null,
)

class MusicPlayerViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val app = application as SimpleMusicApp
    private val scanner = app.mediaStoreScanner
    private val playlistRepository = app.playlistRepository
    private val playbackController = app.playbackController
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val songsFlow = MutableStateFlow<List<Song>>(emptyList())
    private val overlayFlow = MutableStateFlow(
        LocalUiOverlayState(
            sortOption = SongSortOption.fromNameOrDefault(prefs.getString(KEY_SORT_OPTION, null)),
            hiddenSongIds = loadHiddenSongIds(),
        )
    )
    private var scanJob: Job? = null

    val uiState: StateFlow<MusicPlayerUiState> = combine(
        songsFlow,
        playlistRepository.playlists,
        playbackController.state,
        overlayFlow,
    ) { rawSongs, rawPlaylists, playback: PlaybackState, overlay ->
        val visibleRawSongs = rawSongs.filter { it.id !in overlay.hiddenSongIds }
        val hiddenSongs = rawSongs
            .filter { it.id in overlay.hiddenSongIds }
            .sortedByOption(SongSortOption.NEWEST_FIRST)

        val sortedSongs = visibleRawSongs.sortedByOption(overlay.sortOption)
        val filteredSongs = filterSongs(sortedSongs, overlay.searchQuery)
        val filteredPlaylists = filterPlaylists(rawPlaylists, overlay.searchQuery)

        val activeSong = playback.currentSongId
            ?.let { activeId -> sortedSongs.firstOrNull { it.id == activeId } }
            ?: overlay.fallbackCurrentSong?.takeIf { candidate ->
                sortedSongs.any { it.id == candidate.id }
            }

        val effectiveDuration = playback.durationMs
            .takeIf { it > 0L }
            ?: activeSong?.durationMs
            ?: 0L

        val progress = if (effectiveDuration > 0L) {
            (playback.positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        MusicPlayerUiState(
            hasAudioPermission = overlay.hasAudioPermission,
            isLoadingSongs = overlay.isLoadingSongs,
            allSongs = sortedSongs,
            songs = filteredSongs,
            hiddenSongs = hiddenSongs,
            sortOption = overlay.sortOption,
            allPlaylists = rawPlaylists,
            playlists = filteredPlaylists,
            isSearchActive = overlay.isSearchActive,
            searchQuery = overlay.searchQuery,
            selectedPlaylistId = overlay.selectedPlaylistId,
            currentSong = activeSong,
            isPlaying = playback.isPlaying,
            positionMs = playback.positionMs,
            durationMs = effectiveDuration,
            progressFraction = progress,
            shuffleEnabled = playback.shuffleEnabled,
            repeatMode = playback.repeatMode,
            isPlayerExpanded = overlay.isPlayerExpanded && activeSong != null,
            songPendingOptions = overlay.songPendingOptions,
            songPendingDetails = overlay.songPendingDetails,
            songPendingDeleteConfirm = overlay.songPendingDeleteConfirm,
            showHiddenSongsSheet = overlay.showHiddenSongsSheet,
            lastHiddenSongId = overlay.lastHiddenSongId,
            songPendingPlaylistAdd = overlay.songPendingPlaylistAdd,
            playlistPendingSongPickerId = overlay.playlistPendingSongPickerId,
            playlistPendingRename = overlay.playlistPendingRename,
            showCreatePlaylistDialog = overlay.showCreatePlaylistDialog,
            snackbarMessage = overlay.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MusicPlayerUiState(),
    )

    init {
        viewModelScope.launch {
            playlistRepository.loadInitial()
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        val wasGranted = overlayFlow.value.hasAudioPermission
        overlayFlow.update {
            it.copy(
                hasAudioPermission = granted,
                isLoadingSongs = granted && songsFlow.value.isEmpty(),
            )
        }
        if (granted && (!wasGranted || scanJob == null)) {
            startObservingSongs()
        }
    }

    private fun startObservingSongs() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            scanner.observeSongs().collect { scannedSongs ->
                songsFlow.value = scannedSongs
                overlayFlow.update { it.copy(isLoadingSongs = false) }
            }
        }
    }

    fun openSearch() {
        overlayFlow.update { it.copy(isSearchActive = true) }
    }

    fun closeSearch() {
        overlayFlow.update { it.copy(isSearchActive = false, searchQuery = "") }
    }

    fun updateSearchQuery(query: String) {
        overlayFlow.update { it.copy(searchQuery = query) }
    }

    fun setSortOption(option: SongSortOption) {
        prefs.edit().putString(KEY_SORT_OPTION, option.name).apply()
        overlayFlow.update { it.copy(sortOption = option) }
    }

    fun playSongFromAllSongs(song: Song) {
        val library = uiState.value.allSongs
        val index = library.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        overlayFlow.update { it.copy(fallbackCurrentSong = song) }
        playbackController.playQueue(songs = library, startIndex = index, shuffle = false)
    }

    fun playPlaylist(playlist: Playlist, startSong: Song? = null, shuffle: Boolean = false) {
        val playlistSongs = uiState.value.songsForPlaylist(playlist)
        if (playlistSongs.isEmpty()) {
            showMessage("This playlist has no songs yet")
            return
        }
        val startIndex = if (startSong != null) {
            playlistSongs.indexOfFirst { it.id == startSong.id }.coerceAtLeast(0)
        } else {
            0
        }
        overlayFlow.update { it.copy(fallbackCurrentSong = playlistSongs[startIndex]) }
        playbackController.playQueue(songs = playlistSongs, startIndex = startIndex, shuffle = shuffle)
    }

    fun togglePlayPause() {
        val state = uiState.value
        if (state.currentSong == null && state.allSongs.isNotEmpty()) {
            playSongFromAllSongs(state.allSongs.first())
        } else {
            playbackController.togglePlayPause()
        }
    }

    fun skipNext() {
        playbackController.skipNext()
    }

    fun skipPrevious() {
        playbackController.skipPrevious()
    }

    fun seekToFraction(fraction: Float) {
        playbackController.seekToFraction(fraction)
    }

    fun rewind5Seconds() {
        playbackController.seekBy(-5_000L)
    }

    fun forward5Seconds() {
        playbackController.seekBy(5_000L)
    }

    fun toggleShuffle() {
        playbackController.toggleShuffle()
    }

    fun cycleRepeatMode() {
        playbackController.cycleRepeatMode()
    }

    fun setPlayerExpanded(expanded: Boolean) {
        overlayFlow.update { it.copy(isPlayerExpanded = expanded) }
    }

    fun openPlaylist(playlist: Playlist) {
        overlayFlow.update { it.copy(selectedPlaylistId = playlist.id) }
    }

    fun closePlaylistDetail() {
        overlayFlow.update { it.copy(selectedPlaylistId = null) }
    }

    fun openSongOptions(song: Song) {
        overlayFlow.update { it.copy(songPendingOptions = song) }
    }

    fun dismissSongOptions() {
        overlayFlow.update { it.copy(songPendingOptions = null) }
    }

    fun openSongDetails(song: Song) {
        overlayFlow.update {
            it.copy(songPendingOptions = null, songPendingDetails = song)
        }
    }

    fun dismissSongDetails() {
        overlayFlow.update { it.copy(songPendingDetails = null) }
    }

    fun requestDeleteSong(song: Song) {
        overlayFlow.update {
            it.copy(songPendingOptions = null, songPendingDeleteConfirm = song)
        }
    }

    fun dismissDeleteConfirm() {
        overlayFlow.update { it.copy(songPendingDeleteConfirm = null) }
    }

    fun openHiddenSongsSheet() {
        overlayFlow.update { it.copy(showHiddenSongsSheet = true) }
    }

    fun dismissHiddenSongsSheet() {
        overlayFlow.update { it.copy(showHiddenSongsSheet = false) }
    }

    fun hideSong(song: Song) {
        val updated = overlayFlow.value.hiddenSongIds + song.id
        saveHiddenSongIds(updated)
        playbackController.removeSongFromQueue(song.id)
        overlayFlow.update {
            it.copy(
                hiddenSongIds = updated,
                songPendingOptions = null,
                fallbackCurrentSong = if (it.fallbackCurrentSong?.id == song.id) null else it.fallbackCurrentSong,
                lastHiddenSongId = song.id,
                snackbarMessage = "Hid \"${song.title}\" from app",
            )
        }
    }

    fun unhideSong(songId: Long) {
        val updated = overlayFlow.value.hiddenSongIds - songId
        saveHiddenSongIds(updated)
        overlayFlow.update {
            it.copy(
                hiddenSongIds = updated,
                lastHiddenSongId = if (it.lastHiddenSongId == songId) null else it.lastHiddenSongId,
                snackbarMessage = "Song restored",
            )
        }
    }

    fun unhideAllSongs() {
        saveHiddenSongIds(emptySet())
        overlayFlow.update {
            it.copy(
                hiddenSongIds = emptySet(),
                showHiddenSongsSheet = false,
                lastHiddenSongId = null,
                snackbarMessage = "Restored all hidden songs",
            )
        }
    }

    fun onSongDeleted(song: Song) {
        val updatedHidden = overlayFlow.value.hiddenSongIds - song.id
        saveHiddenSongIds(updatedHidden)
        playbackController.removeSongFromQueue(song.id)
        songsFlow.update { current -> current.filterNot { it.id == song.id } }
        viewModelScope.launch {
            playlistRepository.removeSongFromAllPlaylists(song.id)
        }
        overlayFlow.update {
            it.copy(
                hiddenSongIds = updatedHidden,
                songPendingDeleteConfirm = null,
                songPendingOptions = null,
                fallbackCurrentSong = if (it.fallbackCurrentSong?.id == song.id) null else it.fallbackCurrentSong,
                lastHiddenSongId = null,
                snackbarMessage = "Deleted \"${song.title}\"",
            )
        }
    }

    fun onSongDeleteFailed(message: String = "Could not delete file") {
        overlayFlow.update {
            it.copy(
                songPendingDeleteConfirm = null,
                lastHiddenSongId = null,
                snackbarMessage = message,
            )
        }
    }

    fun openAddToPlaylistSheet(song: Song) {
        overlayFlow.update {
            it.copy(songPendingOptions = null, songPendingPlaylistAdd = song)
        }
    }

    fun dismissAddToPlaylistSheet() {
        overlayFlow.update { it.copy(songPendingPlaylistAdd = null) }
    }

    fun openAddSongsToPlaylistPicker(playlist: Playlist) {
        overlayFlow.update { it.copy(playlistPendingSongPickerId = playlist.id) }
    }

    fun dismissAddSongsToPlaylistPicker() {
        overlayFlow.update { it.copy(playlistPendingSongPickerId = null) }
    }

    fun openCreatePlaylistDialog() {
        overlayFlow.update { it.copy(showCreatePlaylistDialog = true) }
    }

    fun dismissCreatePlaylistDialog() {
        overlayFlow.update { it.copy(showCreatePlaylistDialog = false) }
    }

    fun openRenamePlaylistDialog(playlist: Playlist) {
        overlayFlow.update { it.copy(playlistPendingRename = playlist) }
    }

    fun dismissRenamePlaylistDialog() {
        overlayFlow.update { it.copy(playlistPendingRename = null) }
    }

    fun createPlaylist(name: String, initialSong: Song? = null) {
        viewModelScope.launch {
            val created = playlistRepository.createPlaylist(name, initialSong?.id)
            overlayFlow.update {
                it.copy(
                    showCreatePlaylistDialog = false,
                    songPendingPlaylistAdd = null,
                    selectedPlaylistId = if (initialSong == null && created != null) {
                        created.id
                    } else {
                        it.selectedPlaylistId
                    },
                    snackbarMessage = created?.let { pl ->
                        if (initialSong != null) {
                            "Created \"${pl.name}\" and added song"
                        } else {
                            "Created playlist \"${pl.name}\""
                        }
                    },
                )
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            playlistRepository.renamePlaylist(playlistId, newName)
            overlayFlow.update {
                it.copy(
                    playlistPendingRename = null,
                    snackbarMessage = "Playlist renamed",
                )
            }
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlist.id)
            overlayFlow.update {
                it.copy(
                    selectedPlaylistId = if (it.selectedPlaylistId == playlist.id) null else it.selectedPlaylistId,
                    playlistPendingSongPickerId = if (it.playlistPendingSongPickerId == playlist.id) {
                        null
                    } else {
                        it.playlistPendingSongPickerId
                    },
                    snackbarMessage = "Deleted \"${playlist.name}\"",
                )
            }
        }
    }

    fun addSongToPlaylist(playlist: Playlist, song: Song) {
        viewModelScope.launch {
            val added = playlistRepository.addSongToPlaylist(playlist.id, song.id)
            overlayFlow.update {
                it.copy(
                    songPendingPlaylistAdd = null,
                    snackbarMessage = if (added) {
                        "Added to \"${playlist.name}\""
                    } else {
                        "Already in \"${playlist.name}\""
                    },
                )
            }
        }
    }

    fun addSongsToPlaylist(playlist: Playlist, songIds: List<Long>) {
        viewModelScope.launch {
            val addedCount = playlistRepository.addSongsToPlaylist(playlist.id, songIds)
            overlayFlow.update {
                it.copy(
                    playlistPendingSongPickerId = null,
                    snackbarMessage = when (addedCount) {
                        0 -> "Selected songs are already in \"${playlist.name}\""
                        1 -> "Added 1 song to \"${playlist.name}\""
                        else -> "Added $addedCount songs to \"${playlist.name}\""
                    },
                )
            }
        }
    }

    fun removeSongFromPlaylist(playlist: Playlist, song: Song) {
        viewModelScope.launch {
            playlistRepository.removeSongFromPlaylist(playlist.id, song.id)
            showMessage("Removed from \"${playlist.name}\"")
        }
    }

    fun reorderPlaylistSongs(playlist: Playlist, orderedSongIds: List<Long>) {
        viewModelScope.launch {
            playlistRepository.reorderSongsInPlaylist(playlist.id, orderedSongIds)
        }
    }

    fun clearSnackbar() {
        overlayFlow.update { it.copy(snackbarMessage = null, lastHiddenSongId = null) }
    }

    private fun showMessage(message: String) {
        overlayFlow.update { it.copy(snackbarMessage = message, lastHiddenSongId = null) }
    }

    private fun loadHiddenSongIds(): Set<Long> {
        return prefs.getStringSet(KEY_HIDDEN_SONG_IDS, emptySet())
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()
    }

    private fun saveHiddenSongIds(ids: Set<Long>) {
        prefs.edit()
            .putStringSet(KEY_HIDDEN_SONG_IDS, ids.map { it.toString() }.toSet())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "simple_music_prefs"
        private const val KEY_SORT_OPTION = "song_sort_option"
        private const val KEY_HIDDEN_SONG_IDS = "hidden_song_ids"
    }
}
