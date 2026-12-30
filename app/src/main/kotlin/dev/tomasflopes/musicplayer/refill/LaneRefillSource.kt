package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.lanes.asMixSeeds
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Refills a playing lane (ADR 0156, 0158) from the seeds of the queue's own day, also after midnight, over the lane's
 * songs, logged as `lane`. A steered lane (ADR 0147) picks from the whole library, since one lane has too few songs
 * far from its own loudness; an anchor in the library stands in for the seeds.
 */
class LaneRefillSource(
    private val lanes: Lanes,
    private val library: RefillLibrary,
    private val scores: LaneScoreBoard,
    private val engine: MixEngine,
    private val config: MixConfig,
) : RefillSource {
    override fun handles(seed: RefillSeed) = seed is RefillSeed.Lane

    override val lowWater: Int get() = config.refillLowWater

    override suspend fun enabled() = true

    override suspend fun batch(signal: RefillSignal): RefillBatch {
        val day = (signal.seed as? RefillSeed.Lane)?.day ?: return RefillBatch.NONE
        return withContext(Dispatchers.Default) {
            val snapshot = lanes.snapshot()
            val laneSongs = snapshot.map.songs(day.laneId)
            val anchor = signal.steering?.anchor?.takeIf { anchor -> snapshot.library.any { it.id == anchor } }
            val seeds =
                anchor?.let { listOf(MixSeed(MixSeedKind.SONG, it.value)) }
                    ?: lanes.seeds(day, snapshot).asMixSeeds()
            if (seeds.isEmpty()) return@withContext RefillBatch.NONE
            val batch =
                engine.refill(
                    seeds = seeds,
                    library = if (signal.steering == null) laneSongs else snapshot.library,
                    space = snapshot.space,
                    recentlyPlayed = library.recentlyPlayed(config.recentDays),
                    random = config.seed?.let { Random(it) } ?: Random.Default,
                    exclude = library.queued(signal, snapshot.library),
                    precedingArtists = signal.lastArtists,
                    learning = scores.of(laneSongs.mapTo(HashSet()) { it.id }, library.now()),
                    level = signal.steering?.level,
                )
            RefillBatch(batch, PlaySource.LANE)
        }
    }
}
