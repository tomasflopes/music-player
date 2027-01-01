package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverProgress
import dev.tomasflopes.musicplayer.ui.stats.numberText

internal const val ARTIST_PHOTOS_TITLE = "Artist photos from the internet"
internal const val ALBUM_COVERS_TITLE = "Album covers from the internet"

internal fun albumCoverStatus(
    progress: AlbumCoverProgress,
    running: Boolean,
): String? {
    if (progress.total == 0) return null
    val total = numberText(progress.total.toLong())
    return if (running) {
        "Looking for covers, ${numberText(progress.checked.toLong())} of $total"
    } else {
        "${numberText(progress.found.toLong())} of $total found"
    }
}
