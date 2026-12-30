package dev.tomasflopes.musicplayer.lanes

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.Lane
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.ZoneOffset

/** Songs 1..120 are in lane 1 (level 0.2), 121..160 in lane 2 (level 0.8); the other lanes are empty. */
internal val laneSongs: List<Song> =
    (1L..160L).map { testSong(it, artistId = it, title = "Title $it", artistName = "Artist $it") }

internal val laneConfig =
    LaneConfig(
        lanes =
            listOf(0.0 to 0.2, 1.0 to 0.8, 5.0 to 0.0, 6.0 to 0.0, 7.0 to 0.0, 8.0 to 0.0)
                .mapIndexed { index, (x, level) ->
                    Lane(index + 1, "Lane ${index + 1}", listOf(x) + List(6) { 0.0 } + level)
                },
        minDurationMs = 0,
        minSongs = 4,
    )

internal fun laneSpace(): SoundSpace {
    val ids = LongArray(laneSongs.size) { it + 1L }
    val values = FloatArray(ids.size * 7)
    ids.forEachIndexed { row, id -> values[row * 7] = (if (id <= 120) 0f else 1f) + id * 0.0001f }
    return SoundSpace(ids, 7, values, FloatArray(ids.size) { if (ids[it] <= 120) 0.2f else 0.8f })
}

internal class FakeLog(
    var rows: List<PlayEvent> = emptyList(),
) : PlayEventSource {
    override fun observeSince(sinceEpochMs: Long): Flow<List<PlayEvent>> = flowOf(rows)
}

internal fun testLanes(
    log: PlayEventSource = FakeLog(),
    version: Int = 1,
    songs: List<Song> = laneSongs,
    space: SoundSpace = laneSpace(),
): Lanes =
    Lanes(
        vectors =
            object : SoundVectorSource {
                override suspend fun space() = space
            },
        version =
            object : ActiveProfilerVersion {
                override suspend fun current() = version

                override fun observe() = flowOf(version)
            },
        songs = FakeSongReader(songs = songs),
        events = log,
        config = laneConfig,
        dispatcher = Dispatchers.Unconfined,
        zone = { ZoneOffset.UTC },
    )
