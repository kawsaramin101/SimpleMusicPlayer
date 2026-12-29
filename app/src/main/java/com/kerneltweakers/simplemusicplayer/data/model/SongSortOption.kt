package com.kerneltweakers.simplemusicplayer.data.model

enum class SongSortOption(val label: String) {
    NEWEST_FIRST("Newest first"),
    OLDEST_FIRST("Oldest first"),
    TITLE_ASC("Title (A–Z)"),
    TITLE_DESC("Title (Z–A)"),
    ARTIST_ASC("Artist (A–Z)"),
    ALBUM_ASC("Album (A–Z)"),
    DURATION_DESC("Longest first"),
    DURATION_ASC("Shortest first"),
    ;

    companion object {
        val DEFAULT: SongSortOption = NEWEST_FIRST

        fun fromNameOrDefault(name: String?): SongSortOption {
            return entries.firstOrNull { it.name == name } ?: DEFAULT
        }
    }
}

fun List<Song>.sortedByOption(option: SongSortOption): List<Song> {
    return when (option) {
        SongSortOption.NEWEST_FIRST -> sortedWith(
            compareByDescending<Song> { it.dateAddedEpochSec }
                .thenByDescending { it.id }
        )
        SongSortOption.OLDEST_FIRST -> sortedWith(
            compareBy<Song> { it.dateAddedEpochSec }
                .thenBy { it.id }
        )
        SongSortOption.TITLE_ASC -> sortedWith(
            compareBy<Song> { it.title.lowercase() }
                .thenBy { it.artist.lowercase() }
        )
        SongSortOption.TITLE_DESC -> sortedWith(
            compareByDescending<Song> { it.title.lowercase() }
                .thenBy { it.artist.lowercase() }
        )
        SongSortOption.ARTIST_ASC -> sortedWith(
            compareBy<Song> { it.artist.lowercase() }
                .thenBy { it.title.lowercase() }
        )
        SongSortOption.ALBUM_ASC -> sortedWith(
            compareBy<Song> { it.album.lowercase() }
                .thenBy { it.title.lowercase() }
        )
        SongSortOption.DURATION_DESC -> sortedWith(
            compareByDescending<Song> { it.durationMs }
                .thenBy { it.title.lowercase() }
        )
        SongSortOption.DURATION_ASC -> sortedWith(
            compareBy<Song> { it.durationMs }
                .thenBy { it.title.lowercase() }
        )
    }
}
