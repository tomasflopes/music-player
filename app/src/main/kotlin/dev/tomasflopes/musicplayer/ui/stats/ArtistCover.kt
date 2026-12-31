package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.Song

fun artistCoverSong(ranked: List<RankedSong>): Song? {
    val albums =
        ranked
            .groupBy { it.song.albumId ?: it.song.id }
            .values
            .sortedByDescending { album -> album.sumOf { it.count } }
    return albums.firstNotNullOfOrNull { album -> album.firstOrNull { it.song.hasCover }?.song }
        ?: albums.firstOrNull()?.first()?.song
}
