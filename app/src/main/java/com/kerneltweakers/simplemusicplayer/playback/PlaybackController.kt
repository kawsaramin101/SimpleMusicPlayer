package com.kerneltweakers.simplemusicplayer.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.kerneltweakers.simplemusicplayer.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

@Immutable
data class PlaybackState(
    val currentSongId: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

class PlaybackController(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var pendingAction: ((MediaController) -> Unit)? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startProgressTicker()
            } else {
                stopProgressTicker()
            }
            controller?.let { syncFromPlayer(it) }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java),
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mediaController ->
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    syncFromPlayer(mediaController)
                    if (mediaController.isPlaying) {
                        startProgressTicker()
                    }
                    pendingAction?.invoke(mediaController)
                    pendingAction = null
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun playQueue(
        songs: List<Song>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
    ) {
        if (songs.isEmpty()) return
        val clampedIndex = startIndex.coerceIn(0, songs.lastIndex)
        withController { player ->
            val mediaItems = songs.map { it.toMediaItem() }
            player.shuffleModeEnabled = shuffle
            player.setMediaItems(mediaItems, clampedIndex, 0L)
            player.prepare()
            player.play()
        }
    }

    fun togglePlayPause() {
        withController { player ->
            if (player.isPlaying) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                }
                player.play()
            }
        }
    }

    fun skipNext() {
        withController { player ->
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.play()
            } else if (player.mediaItemCount > 0) {
                player.seekTo(0, 0L)
                player.play()
            }
        }
    }

    fun skipPrevious() {
        withController { player ->
            if (player.currentPosition > 3_000L) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
                player.play()
            } else if (player.mediaItemCount > 0) {
                player.seekTo(player.mediaItemCount - 1, 0L)
                player.play()
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        withController { player ->
            val duration = player.duration.coerceAtLeast(0L)
            if (duration > 0L) {
                val targetMs = (duration * fraction.coerceIn(0f, 1f)).toLong()
                player.seekTo(targetMs)
                _state.update { it.copy(positionMs = targetMs) }
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        withController { player ->
            val duration = player.duration.takeIf { it > 0L }
            val rawTarget = player.currentPosition + deltaMs
            val targetMs = if (duration != null) {
                rawTarget.coerceIn(0L, duration)
            } else {
                rawTarget.coerceAtLeast(0L)
            }
            player.seekTo(targetMs)
            _state.update { it.copy(positionMs = targetMs) }
        }
    }

    fun toggleShuffle() {
        withController { player ->
            player.shuffleModeEnabled = !player.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        withController { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun removeSongFromQueue(songId: Long) {
        val targetMediaId = songId.toString()
        controller?.let { player ->
            for (index in player.mediaItemCount - 1 downTo 0) {
                if (player.getMediaItemAt(index).mediaId == targetMediaId) {
                    player.removeMediaItem(index)
                }
            }
            if (player.mediaItemCount == 0) {
                player.stop()
                player.clearMediaItems()
            }
            syncFromPlayer(player)
        }
    }

    private fun withController(action: (MediaController) -> Unit) {
        val current = controller
        if (current != null) {
            action(current)
        } else {
            pendingAction = action
            connect()
        }
    }

    private fun syncFromPlayer(player: Player) {
        val songId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val duration = player.duration.takeIf { it > 0L } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)
        val repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        _state.value = PlaybackState(
            currentSongId = songId,
            isPlaying = player.isPlaying,
            positionMs = position,
            durationMs = duration,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = repeatMode,
        )
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                controller?.let { player ->
                    val duration = player.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = duration,
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun Song.toMediaItem(): MediaItem {
        val resolvedArtworkUri = albumArtUri
            ?.takeIf { it.isNotBlank() }
            ?.let { Uri.parse(it) }
            ?: AppIconFallbackBitmapLoader.FALLBACK_APP_ICON_URI

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(resolvedArtworkUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
