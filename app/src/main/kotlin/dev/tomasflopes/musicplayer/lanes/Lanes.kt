package dev.tomasflopes.musicplayer.lanes

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneMap
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneSeeds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** The library, its sound and its lanes as of one moment. */
class LaneSnapshot(
    val space: SoundSpace,
    val library: List<Song>,
    val map: LaneMap,
)

/**
 * The lanes of the library (ADR 0155, 0156), read off the main thread. The [LaneMap] is built once per sound space and
 * library list; with another active profiler version it is empty, so there are no lanes anywhere.
 */
@Suppress("LongParameterList")
class Lanes(
    private val vectors: SoundVectorSource,
    private val version: ActiveProfilerVersion,
    private val songs: SongReader,
    private val events: PlayEventSource,
    private val config: LaneConfig,
    private val dispatcher: CoroutineDispatcher,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val seeds = LaneSeeds(config)

    @Volatile
    private var cached: LaneSnapshot? = null

    suspend fun snapshot(): LaneSnapshot =
        withContext(dispatcher) {
            val space = vectors.space()
            val library = songs.observeSongs().first()
            if (version.current() != config.profilerVersion) {
                return@withContext LaneSnapshot(space, library, LaneMap.EMPTY)
            }
            cached?.takeIf { it.space === space && it.library === library }
                ?: LaneSnapshot(space, library, LaneMap.of(space, library, config)).also { cached = it }
        }

    /** The seeds of each of [days], from one read of the log; an empty list for a lane without a mix. */
    suspend fun seeds(
        snapshot: LaneSnapshot,
        days: List<LaneDay>,
    ): List<List<Song>> =
        withContext(dispatcher) {
            val log = events.observeSince(0).first()
            days.map { seeds.pick(it, zone(), snapshot.map, snapshot.space, log) }
        }

    suspend fun seeds(
        day: LaneDay,
        snapshot: LaneSnapshot? = null,
    ): List<Song> = seeds(snapshot ?: snapshot(), listOf(day)).single()
}
