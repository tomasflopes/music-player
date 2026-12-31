package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongId

internal object CoverUri {
    private const val PREFIX = "musicplayer://cover/"

    fun of(songId: SongId): String = "$PREFIX${songId.value}"

    fun songIdOf(uri: String): SongId? {
        if (!uri.startsWith(PREFIX)) return null
        val id = uri.removePrefix(PREFIX)
        return id.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toLongOrNull()?.let(::SongId)
    }
}
