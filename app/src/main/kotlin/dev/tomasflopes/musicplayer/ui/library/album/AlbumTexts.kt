package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Song

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L

/** "31 min", or "1 h 12 min" from an hour up. A song without a duration counts as nothing. */
internal fun albumDurationText(songs: List<Song>): String {
    val minutes = songs.sumOf { it.durationMs.coerceAtLeast(0) } / MS_PER_MINUTE
    return if (minutes < MINUTES_PER_HOUR) {
        "$minutes min"
    } else {
        "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
    }
}

/** The track's artist when it is not the album's, else nothing. */
internal fun trackArtist(
    song: Song,
    album: Album,
): String? = song.artistName.takeUnless { it.equals(album.albumArtist, ignoreCase = true) }
