package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongId

internal object CoverUri {
    private const val PREFIX = "musicplayer://cover/"
    private const val PICTURE = "?picture="

    fun of(
        songId: SongId,
        picture: String? = null,
    ): String = "$PREFIX${songId.value}" + picture?.let { "$PICTURE$it" }.orEmpty()

    fun songIdOf(uri: String): SongId? {
        if (!uri.startsWith(PREFIX)) return null
        val id = uri.removePrefix(PREFIX).substringBefore(PICTURE)
        return id.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toLongOrNull()?.let(::SongId)
    }
}
