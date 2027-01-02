package dev.tomasflopes.musicplayer.lanes

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.styles.SongStyle
import dev.tomasflopes.musicplayer.core.model.styles.StyleSource
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneMap
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneSeeds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.ZoneId

class LaneSnapshot(
    val space: SoundSpace,
    val library: List<Song>,
    val map: LaneMap,
    val styleMap: LaneMap = LaneMap.EMPTY,
) {
    fun mapOf(laneId: Int): LaneMap = if (laneId in LaneDay.STYLE_IDS) styleMap else map

    fun songs(laneId: Int): List<Song> = mapOf(laneId).songs(laneId)
}

@Suppress("LongParameterList") // one argument per dependency, wired in a Hilt module
class Lanes(
    private val vectors: SoundVectorSource,
    private val version: ActiveProfilerVersion,
    private val songs: SongReader,
    private val events: PlayEventSource,
    private val styles: StyleSource,
    private val config: LaneConfig,
    private val dispatcher: CoroutineDispatcher,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val seeds = LaneSeeds(config)

    @Volatile
    private var cached: Built? = null

    suspend fun snapshot(): LaneSnapshot =
        withContext(dispatcher) {
            val space = vectors.space()
            val library = songs.observeSongs().first()
            val styled = styles.observe().first().songs
            val current = version.current() == config.profilerVersion
            cached
                ?.takeIf {
                    it.snapshot.space === space &&
                        it.snapshot.library === library &&
                        it.styled == styled &&
                        it.current == current
                }?.snapshot
                ?: LaneSnapshot(
                    space,
                    library,
                    if (current) LaneMap.of(space, library, config) else LaneMap.EMPTY,
                    LaneMap.given(space, library, styled, config),
                ).also { cached = Built(it, styled, current) }
        }

    suspend fun seeds(
        snapshot: LaneSnapshot,
        days: List<LaneDay>,
    ): List<List<Song>> =
        withContext(dispatcher) {
            val log = events.observeSince(0).first()
            days.map { seeds.pick(it, zone(), snapshot.mapOf(it.laneId), snapshot.space, log) }
        }

    suspend fun seeds(
        day: LaneDay,
        snapshot: LaneSnapshot? = null,
    ): List<Song> = seeds(snapshot ?: snapshot(), listOf(day)).single()

    private class Built(
        val snapshot: LaneSnapshot,
        val styled: List<SongStyle>,
        val current: Boolean,
    )
}
