package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.Song

/**
 * The song whose cover stands for an artist in a period: from the album with the most counted plays (a song without
 * an album is its own album), the higher-ranked song first on a tie. An album without a cover gives way to the next;
 * with none at all the first song is returned, whose picture is the initials tile. [ranked] is best first.
 */
fun artistCoverSong(ranked: List<RankedSong>): Song? {
    val albums =
        ranked
            .groupBy { it.song.albumId ?: it.song.id }
            .values
            // Stable, and groups stand in the order of their best song.
            .sortedByDescending { album -> album.sumOf { it.count } }
    return albums.firstNotNullOfOrNull { album -> album.firstOrNull { it.song.hasCover }?.song }
        ?: albums.firstOrNull()?.first()?.song
}
