package dev.tomasflopes.musicplayer.core.search

object ArtistSpellings {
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
