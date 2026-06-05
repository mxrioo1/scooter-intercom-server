package com.scooterintercom.music

import androidx.compose.runtime.mutableStateOf
import java.io.File

class MusicPlaylistManager(private val storageDir: File) {
    private val _files = mutableStateOf<List<File>>(emptyList())
    val filesState get() = _files
    val files: List<File> get() = _files.value

    init { refreshPlaylist() }

    fun refreshPlaylist() {
        _files.value = storageDir.listFiles { _, name ->
            name.endsWith(".mp3", ignoreCase = true)
        }?.sortedBy { it.name } ?: emptyList()
    }

    fun deleteTrack(file: File) {
        file.delete()
        refreshPlaylist()
    }
}
