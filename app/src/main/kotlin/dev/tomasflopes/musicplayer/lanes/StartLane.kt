package dev.tomasflopes.musicplayer.lanes

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.RefillLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** The seeds as the mix engine takes them. */
internal fun List<Song>.asMixSeeds() = map { MixSeed(MixSeedKind.SONG, it.id.value) }

/**
 * Plays a lane's day (ADR 0156): one [MixEngine] batch from its seeds over the lane's songs only, logged as `lane`.
 * A lane with no mix plays nothing and says so.
 */
class StartLane(
    private val lanes: Lanes,
    private val library: RefillLibrary,
    private val scores: LaneScoreBoard,
    private val engine: MixEngine,
    private val config: MixConfig,
    private val playback: PlaybackController,
    private val messages: ShortMessages,
) {
    suspend operator fun invoke(day: LaneDay) {
        val batch =
            withContext(Dispatchers.Default) {
                val snapshot = lanes.snapshot()
                val seeds = lanes.seeds(day, snapshot)
                if (seeds.isEmpty()) return@withContext emptyList()
                val songs = snapshot.map.songs(day.laneId)
                engine.pick(
                    seeds = seeds.asMixSeeds(),
                    library = songs,
                    space = snapshot.space,
                    recentlyPlayed = library.recentlyPlayed(config.recentDays),
                    random = config.seed?.let { Random(it) } ?: Random.Default,
                    learning = scores.of(songs.mapTo(HashSet()) { it.id }, library.now()),
                )
            }
        if (batch.isEmpty()) {
            messages.show(NO_SONGS)
        } else {
            playback.play(
                PlayRequest(
                    songs = batch.map { it.ref },
                    startIndex = 0,
                    shuffle = false,
                    source = PlaySource.LANE,
                    picked = true,
                    laneSeed = day.packed(),
                ),
            )
        }
    }

    companion object {
        const val NO_SONGS = "No songs for this mix yet"
    }
}
