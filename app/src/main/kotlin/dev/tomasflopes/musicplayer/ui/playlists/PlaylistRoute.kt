package dev.tomasflopes.musicplayer.ui.playlists

import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId

object PlaylistRoute {
    const val ARG_ID = "id"
    const val PATTERN = "playlist/{$ARG_ID}"

    fun create(id: PlaylistId) = "playlist/${id.value}"
}

object PlaylistPickerRoute {
    const val ARG_ID = "id"
    const val PATTERN = "playlist/{$ARG_ID}/add"

    fun create(id: PlaylistId) = "playlist/${id.value}/add"
}

fun ((String) -> Unit).openNewPlaylist(id: PlaylistId) {
    invoke(PlaylistRoute.create(id))
    invoke(PlaylistPickerRoute.create(id))
}
