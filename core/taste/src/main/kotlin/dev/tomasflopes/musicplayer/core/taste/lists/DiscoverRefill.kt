package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import kotlin.random.Random

class DiscoverRefill(
    private val rule: DiscoverRule,
    private val config: DiscoverConfig = DiscoverConfig(),
) {
    fun batch(
        input: DiscoverInput,
        queued: Collection<Song>,
        precedingArtists: List<ArtistId>,
        random: Random,
    ): List<Song> {
        val asHeard =
            DiscoverInput(
                library = input.library,
                heard = input.heard + queued.map { it.id },
                artistScores = input.artistScores,
                songScores = input.songScores,
                space = input.space,
            )
        return rule
            .pick(asHeard, random)
            .take(config.refillBatchSize)
            .spreadByArtist(config.artistGap, precedingArtists)
    }
}
