package dev.tomasflopes.musicplayer.core.model.playlists

object PlaylistName {
    const val MAX_LENGTH = 80

    fun clean(raw: String): String? =
        raw
            .trim()
            .take(MAX_LENGTH)
            .trimEnd()
            .ifEmpty { null }
}
