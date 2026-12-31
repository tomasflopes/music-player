package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.stats.ArtistPlays
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig

data class Comeback(
    val artistId: ArtistId,
    val plays: Int,
    val previousPlays: Int,
) {
    val rise: Int get() = plays - previousPlays
}

class ComebackArtist(
    private val config: StatsConfig,
) {
    fun of(
        current: List<ArtistPlays>,
        previous: List<ArtistPlays>,
    ): Comeback? {
        if (previous.isEmpty()) return null
        val before = previous.associate { it.artistId to it.plays }
        return current
            .map { Comeback(it.artistId, it.plays, before[it.artistId] ?: 0) }
            .filter { it.rise >= config.comebackMinRise }
            .minWithOrNull(
                compareByDescending<Comeback> { it.rise }.thenByDescending { it.plays }.thenBy { it.artistId.value },
            )
    }
}
