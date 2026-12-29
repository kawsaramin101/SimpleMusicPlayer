package com.kerneltweakers.simplemusicplayer.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.kerneltweakers.simplemusicplayer.R
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Loads song cover art for external system media controls (notification shade,
 * lock screen, Bluetooth/Auto) and falls back to the Music Player app icon
 * whenever a track has no cover artwork.
 */
@OptIn(UnstableApi::class)
class AppIconFallbackBitmapLoader(
    private val context: Context,
) : BitmapLoader {

    private val rawExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val listeningExecutor = MoreExecutors.listeningDecorator(rawExecutor)

    private val appIconBitmap: Bitmap by lazy { renderAppIconBitmap(sizePx = 512) }

    @Volatile
    private var lastUri: Uri? = null

    @Volatile
    private var lastUriBitmap: Bitmap? = null

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/", ignoreCase = true)
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return listeningExecutor.submit<Bitmap> {
            runCatching {
                BitmapFactory.decodeByteArray(data, 0, data.size)
            }.getOrNull() ?: appIconBitmap
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        if (uri == FALLBACK_APP_ICON_URI) {
            return Futures.immediateFuture(appIconBitmap)
        }
        if (uri == lastUri) {
            lastUriBitmap?.let { return Futures.immediateFuture(it) }
        }
        return listeningExecutor.submit<Bitmap> {
            val decoded = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull() ?: appIconBitmap
            lastUri = uri
            lastUriBitmap = decoded
            decoded
        }
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap> {
        val artworkData = metadata.artworkData
        if (artworkData != null && artworkData.isNotEmpty()) {
            return decodeBitmap(artworkData)
        }
        val artworkUri = metadata.artworkUri
        if (artworkUri != null) {
            return loadBitmap(artworkUri)
        }
        return Futures.immediateFuture(appIconBitmap)
    }

    fun release() {
        rawExecutor.shutdown()
    }

    private fun renderAppIconBitmap(sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Edge-to-edge warm paper background so the notification thumbnail has no empty corners
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.let { bg ->
            bg.setBounds(0, 0, sizePx, sizePx)
            bg.draw(canvas)
        }

        // Crop adaptive 108dp bleed to the 72dp visible safe zone (1.5x scale)
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.let { fg ->
            val bleedOffset = sizePx / 4
            fg.setBounds(-bleedOffset, -bleedOffset, sizePx + bleedOffset, sizePx + bleedOffset)
            fg.draw(canvas)
        }

        return bitmap
    }

    companion object {
        val FALLBACK_APP_ICON_URI: Uri = Uri.parse("appicon://music-player/default")
    }
}
