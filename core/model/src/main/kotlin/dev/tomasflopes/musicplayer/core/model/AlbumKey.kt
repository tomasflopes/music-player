package dev.tomasflopes.musicplayer.core.model

data class AlbumKey(
    val title: String,
    val albumArtist: String,
) {
    companion object {
        fun of(
            album: String?,
            albumArtist: String?,
            artist: String?,
        ): AlbumKey? {
            val title = album?.takeIf { it.isNotBlank() } ?: return null
            val owner =
                albumArtist?.takeIf { it.isNotBlank() }
                    ?: artist?.takeIf { it.isNotBlank() }
                    ?: DisplayFallbacks.UNKNOWN_ARTIST
            return AlbumKey(title, owner)
        }
    }
}
