package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackProgress
import dev.tomasflopes.musicplayer.ui.stats.numberText

internal const val ARTIST_PHOTOS_TITLE = "Artist photos from the internet"
internal const val ALBUM_COVERS_TITLE = "Album covers and track numbers"
internal const val ALBUM_LOOKUP_EXPLANATION =
    "Looks up missing covers and track numbers by artist and album title on Deezer. Nothing else is sent."

internal fun albumCoverStatus(
    covers: AlbumCoverProgress,
    tracks: AlbumTrackProgress,
    running: Boolean,
): String? {
    val parts =
        listOfNotNull(
            count(covers.found, covers.total, "covers"),
            count(tracks.found, tracks.total, "albums in order"),
        )
    if (parts.isEmpty()) return null
    return (if (running) "Looking up, " else "") + parts.joinToString()
}

private fun count(
    found: Int,
    total: Int,
    what: String,
): String? = if (total == 0) null else "${numberText(found.toLong())} of ${numberText(total.toLong())} $what"
