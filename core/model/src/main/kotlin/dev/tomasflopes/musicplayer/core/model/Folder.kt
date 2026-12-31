package dev.tomasflopes.musicplayer.core.model

data class Folder(
    val path: String,
    val name: String,
    val parentPath: String?,
    val songCount: Int,
)
