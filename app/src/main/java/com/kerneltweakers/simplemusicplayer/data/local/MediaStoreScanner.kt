package com.kerneltweakers.simplemusicplayer.data.local

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.kerneltweakers.simplemusicplayer.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File

class MediaStoreScanner(
    private val contentResolver: ContentResolver,
) {
    fun observeSongs(): Flow<List<Song>> = callbackFlow {
        val emitSongs = {
            launch(Dispatchers.IO) {
                trySend(querySongs())
            }
        }

        emitSongs()

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                emitSongs()
            }
        }

        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer,
        )

        awaitClose {
            contentResolver.unregisterContentObserver(observer)
        }
    }.flowOn(Dispatchers.IO)

    fun querySongs(): List<Song> {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Audio.Media.DATA
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            pathColumn,
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC, ${MediaStore.Audio.Media._ID} DESC"

        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val mimeTypeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val pathCol = cursor.getColumnIndex(pathColumn)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                val rawAlbum = cursor.getString(albumCol).orEmpty().trim()
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol)
                val dateAdded = cursor.getLong(dateAddedCol)
                val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                val mimeType = if (mimeTypeCol >= 0) cursor.getString(mimeTypeCol).orEmpty() else ""
                val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    rawPath.trimEnd('/')
                } else {
                    File(rawPath).parent.orEmpty()
                }

                val contentUri = ContentUris.withAppendedId(collection, id).toString()
                val albumArtUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                } else {
                    null
                }

                songs.add(
                    Song(
                        id = id,
                        title = rawTitle.ifEmpty { displayName.substringBeforeLast('.').ifEmpty { "Unknown Song" } },
                        artist = if (rawArtist.isEmpty() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist,
                        album = if (rawAlbum.isEmpty() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum,
                        durationMs = durationMs,
                        dateAddedEpochSec = dateAdded,
                        contentUri = contentUri,
                        albumArtUri = albumArtUri,
                        displayName = displayName,
                        sizeBytes = sizeBytes,
                        mimeType = mimeType,
                        folderPath = folderPath,
                    )
                )
            }
        }

        return songs
    }
}
