package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Song

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L

internal fun albumDurationText(songs: List<Song>): String {
    val minutes = songs.sumOf { it.durationMs.coerceAtLeast(0) } / MS_PER_MINUTE
    return if (minutes < MINUTES_PER_HOUR) {
        "$minutes min"
    } else {
        "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
    }
}

internal fun trackArtist(
    song: Song,
    album: Album,
): String? = song.artistName.takeUnless { it.equals(album.albumArtist, ignoreCase = true) }
