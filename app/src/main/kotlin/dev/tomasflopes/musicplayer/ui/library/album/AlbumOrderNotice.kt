package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumSong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.trackSignature
import dev.tomasflopes.musicplayer.core.model.Song

sealed interface AlbumOrderNotice {
    data object InOrder : AlbumOrderNotice

    data class Partial(
        val numbered: Int,
        val total: Int,
    ) : AlbumOrderNotice

    data object NotFound : AlbumOrderNotice

    data object NotChecked : AlbumOrderNotice

    data object ByFileName : AlbumOrderNotice
}

fun albumOrderNotice(
    songs: List<Song>,
    lookup: TrackLookup?,
    online: Boolean,
): AlbumOrderNotice? {
    if (songs.size < 2) return null
    val numbered = songs.count { it.trackNumber != null }
    return when {
        numbered == songs.size -> AlbumOrderNotice.InOrder
        numbered > 0 -> AlbumOrderNotice.Partial(numbered, songs.size)
        lookup != null && !lookup.found && lookup.fits(songs) -> AlbumOrderNotice.NotFound
        online -> AlbumOrderNotice.NotChecked
        else -> AlbumOrderNotice.ByFileName
    }
}

private fun TrackLookup.fits(songs: List<Song>): Boolean =
    signature == trackSignature(songs.map { AlbumSong(it.id, it.title, it.durationMs) })
