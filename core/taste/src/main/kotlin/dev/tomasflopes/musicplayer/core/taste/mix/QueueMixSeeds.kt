package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.mixes.MixLimits
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixSeedConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lists.HeardRule
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import kotlinx.coroutines.flow.first
import java.time.Clock

class QueueMixSeeds(
    private val events: PlayEventSource,
    private val clock: Clock,
    private val config: MixSeedConfig = MixSeedConfig(),
    tasteConfig: TasteConfig = TasteConfig(),
) {
    private val listened = HeardRule(HeardConfig(minSkips = Int.MAX_VALUE), tasteConfig)

    suspend operator fun invoke(
        queueSeed: Song?,
        current: Song,
        played: List<Song>,
    ): List<Song> {
        val since = clock.millis() - config.listenWindowMs
        val heard = listened.heard(events.observeSince(since).first())
        val fromQueue = played.asReversed().filter { it.id in heard }
        return (listOfNotNull(queueSeed, current) + fromQueue)
            .distinctBy { it.duplicateKey() }
            .take(MixLimits.MAX_SEEDS)
    }
}
