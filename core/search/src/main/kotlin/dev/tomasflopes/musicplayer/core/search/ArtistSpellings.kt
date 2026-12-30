package dev.tomasflopes.musicplayer.core.search

/**
 * Which artists are another spelling of which (ADR 0165): same [artistKey], and the one with the most songs,
 * then the lowest id, wins. A group without any song in the library is left alone.
 */
object ArtistSpellings {
    /** Losing id to winning id. */
    fun merges(artists: Collection<KnownArtist>): Map<Long, Long> =
        buildMap {
            artists
                .groupBy { artistKey(it.name) }
                .forEach { (key, spellings) ->
                    if (key.isEmpty() || spellings.size < 2 || spellings.all { it.songCount == 0 }) return@forEach
                    val winner = spellings.minWith(compareByDescending<KnownArtist> { it.songCount }.thenBy { it.id })
                    spellings.filter { it.id != winner.id }.forEach { put(it.id, winner.id) }
                }
        }
}
