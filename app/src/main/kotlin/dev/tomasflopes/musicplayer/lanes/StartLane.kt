package dev.tomasflopes.musicplayer.lanes

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.RefillLibrary
import dev.tomasflopes.musicplayer.refill.randomFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun List<Song>.asMixSeeds() = map { MixSeed(MixSeedKind.SONG, it.id.value) }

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
                    random = randomFrom(config.seed),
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
                    seed = RefillSeed.Lane(day),
                ),
            )
        }
    }

    companion object {
        const val NO_SONGS = "No songs for this mix yet"
    }
}
