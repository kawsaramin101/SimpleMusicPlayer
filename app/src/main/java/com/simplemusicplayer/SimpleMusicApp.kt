package com.simplemusicplayer

import android.app.Application
import com.simplemusicplayer.data.local.JsonFilePlaylistStorage
import com.simplemusicplayer.data.local.MediaStoreScanner
import com.simplemusicplayer.data.repository.PlaylistRepository
import com.simplemusicplayer.playback.PlaybackController
import java.io.File

class SimpleMusicApp : Application() {

    lateinit var mediaStoreScanner: MediaStoreScanner
        private set

    lateinit var playlistRepository: PlaylistRepository
        private set

    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        mediaStoreScanner = MediaStoreScanner(contentResolver)
        playlistRepository = PlaylistRepository(
            storage = JsonFilePlaylistStorage(File(filesDir, "playlists.json")),
        )
        playbackController = PlaybackController(this).apply {
            connect()
        }
    }
}
