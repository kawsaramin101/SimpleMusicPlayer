package com.kerneltweakers.simplemusicplayer.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val songIds: List<Long> = emptyList(),
    val updatedAtEpochSec: Long,
) {
    val songCount: Int
        get() = songIds.size
}
