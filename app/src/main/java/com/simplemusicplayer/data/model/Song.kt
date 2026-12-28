package com.simplemusicplayer.data.model

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedEpochSec: Long,
    val contentUri: String = "",
    val albumArtUri: String? = null,
) {
    fun formattedDuration(): String {
        val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}
