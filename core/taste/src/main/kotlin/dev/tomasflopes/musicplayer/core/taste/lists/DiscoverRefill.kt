package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import kotlin.random.Random

/**
 * The next batch of a Discover queue (ADR 0116): the same [rule] as the Discover list, run as if every queued song had
 * been heard, so it gives the next best unheard songs. The first [DiscoverConfig.refillBatchSize] of them are spread
 * again so the artist gap holds across the seam. Pure Kotlin.
 */
class DiscoverRefill(
    private val rule: DiscoverRule,
    private val config: DiscoverConfig = DiscoverConfig(),
) {
    /**
     * @param input what the Discover list reads; [DiscoverInput.played] is the songs the log has heard of.
     * @param queued every song already in the queue, played ones included.
     * @param precedingArtists main artists of the songs that play right before the batch, oldest first.
     */
    fun batch(
        input: DiscoverInput,
        queued: Collection<Song>,
        precedingArtists: List<ArtistId>,
        random: Random,
    ): List<Song> {
        val asHeard =
            DiscoverInput(
                library = input.library,
                played = input.played + queued.map { it.id },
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
