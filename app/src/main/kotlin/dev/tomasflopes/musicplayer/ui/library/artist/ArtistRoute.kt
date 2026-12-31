package dev.tomasflopes.musicplayer.ui.library.artist

import dev.tomasflopes.musicplayer.core.model.ArtistId

object ArtistRoute {
    const val ARG_ID = "id"
    const val PATTERN = "artist/{$ARG_ID}"

    fun create(id: ArtistId) = "artist/${id.value}"
}
