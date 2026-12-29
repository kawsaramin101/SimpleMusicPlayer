package com.kerneltweakers.simplemusicplayer.data.local

import com.kerneltweakers.simplemusicplayer.data.model.Playlist
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

interface PlaylistStorage {
    fun load(): List<Playlist>
    fun save(playlists: List<Playlist>)
}

class JsonFilePlaylistStorage(
    private val file: File,
) : PlaylistStorage {

    override fun load(): List<Playlist> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val content = file.readText()
            if (content.isBlank()) return emptyList()
            val array = JSONArray(content)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val songIdsArray = obj.optJSONArray("songIds") ?: JSONArray()
                    val songIds = buildList(songIdsArray.length()) {
                        for (j in 0 until songIdsArray.length()) {
                            add(songIdsArray.getLong(j))
                        }
                    }
                    add(
                        Playlist(
                            id = obj.getLong("id"),
                            name = obj.getString("name"),
                            songIds = songIds,
                            updatedAtEpochSec = obj.optLong("updatedAtEpochSec", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    override fun save(playlists: List<Playlist>) {
        val array = JSONArray()
        playlists.forEach { playlist ->
            val songIdsArray = JSONArray()
            playlist.songIds.forEach { songIdsArray.put(it) }
            val obj = JSONObject().apply {
                put("id", playlist.id)
                put("name", playlist.name)
                put("songIds", songIdsArray)
                put("updatedAtEpochSec", playlist.updatedAtEpochSec)
            }
            array.put(obj)
        }

        file.parentFile?.mkdirs()
        val tempFile = File(file.parentFile, "${file.name}.tmp")
        tempFile.writeText(array.toString())
        if (!tempFile.renameTo(file)) {
            file.writeText(array.toString())
            tempFile.delete()
        }
    }
}
