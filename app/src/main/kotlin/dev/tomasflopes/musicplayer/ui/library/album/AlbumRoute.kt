package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.model.AlbumId

object AlbumRoute {
    const val ARG_ID = "id"
    const val PATTERN = "album/{$ARG_ID}"

    fun create(id: AlbumId) = "album/${id.value}"
}
