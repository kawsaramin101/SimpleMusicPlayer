package com.kerneltweakers.simplemusicplayer.data.model

import androidx.compose.runtime.Immutable
import java.text.DateFormat
import java.util.Date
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
    val displayName: String = "",
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val folderPath: String = "",
) {
    fun formattedDuration(): String {
        val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }

    fun formattedFileSize(): String {
        if (sizeBytes <= 0L) return "Unknown"
        val kb = sizeBytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.getDefault(), "%.2f MB", mb)
            kb >= 1.0 -> String.format(Locale.getDefault(), "%.0f KB", kb)
            else -> "$sizeBytes B"
        }
    }

    fun formattedDateAdded(): String {
        if (dateAddedEpochSec <= 0L) return "Unknown"
        val formatter = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        return formatter.format(Date(dateAddedEpochSec * 1000L))
    }

    fun formattedFormat(): String {
        val ext = displayName.substringAfterLast('.', "").uppercase(Locale.getDefault())
        return when {
            ext.isNotEmpty() && mimeType.isNotEmpty() -> "$ext ($mimeType)"
            ext.isNotEmpty() -> ext
            mimeType.isNotEmpty() -> mimeType
            else -> "Unknown"
        }
    }

    fun formattedFilePath(): String {
        val folder = folderPath.trimEnd('/')
        val name = displayName.trim()
        return when {
            folder.isNotEmpty() && name.isNotEmpty() -> "$folder/$name"
            name.isNotEmpty() -> name
            folder.isNotEmpty() -> folder
            else -> "Unknown"
        }
    }
}
