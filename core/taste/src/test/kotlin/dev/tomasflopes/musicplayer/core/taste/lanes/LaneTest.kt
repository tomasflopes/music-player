package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.styles.SongStyle
import dev.tomasflopes.musicplayer.core.model.testSong
import dev.tomasflopes.musicplayer.core.taste.config.Lane
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

private const val DAY_MS = 86_400_000L
private const val DURATION = 200_000L

private fun song(
    id: Long,
    title: String = "Song $id",
    durationMs: Long = DURATION,
) = testSong(id, title, artistId = id).copy(
    durationMs = durationMs,
    contentUri = "content://$id",
)

private val CONFIG =
    LaneConfig(
        lanes = (1..6).map { Lane(it, "Lane $it", listOf(it - 1.0) + List(7) { 0.0 }) },
        minSongs = 4,
    )

private fun points(at: Map<Long, Float>): SoundSpace {
    val ids = at.keys.sorted().toLongArray()
    val values = FloatArray(ids.size * 7)
    ids.forEachIndexed { row, id -> values[row * 7] = at.getValue(id) }
    return SoundSpace(ids, 7, values, FloatArray(ids.size))
}

private fun play(
    id: Long,
    at: Long,
    listenedMs: Long = DURATION,
) = PlayEvent(SongId(id), at, listenedMs, DURATION, EndedBy.COMPLETED, PlaySource.SONGS, StartedBy.PICKED, false)

class LaneMapTest {
    @Test
    fun `nearest centre, a tie to the lower id, duration limits and margin order`() {
        val space = points(mapOf(1L to 0.4f, 2L to 0.5f, 3L to 0f, 4L to 0.9f, 5L to 0f, 6L to 0f, 7L to 0f))
        val library =
            listOf(song(1), song(2), song(3), song(4), song(5, durationMs = 89_999), song(6, durationMs = 600_001)) +
                song(8)

        val map = LaneMap.of(space, library, CONFIG)

        assertEquals(listOf(3L, 1L, 2L), map.songs(1).map { it.id.value })
        assertEquals(listOf(4L), map.songs(2).map { it.id.value })
        assertNull(map.laneOf(SongId(5)))
        assertNull(map.laneOf(SongId(6)))
        assertNull(map.laneOf(SongId(8)))
    }

    @Test
    fun `given groups are kept in margin order, without unplaceable or wrong length songs`() {
        val space = points((1L..4L).associateWith { 0f })
        val library = listOf(song(1), song(2), song(3), song(4, durationMs = 600_001), song(5))
        val placements = listOf(1L to 0.1, 2L to 0.9, 3L to 0.5, 4L to 1.0, 5L to 1.0, 6L to 1.0)

        val map =
            LaneMap.given(space, library, placements.map { SongStyle(SongId(it.first), 11, it.second) }, CONFIG)

        assertEquals(listOf(2L, 3L, 1L), map.songs(11).map { it.id.value })
        assertEquals(11, map.laneOf(SongId(1)))
        assertNull(map.laneOf(SongId(4)))
        assertNull(map.laneOf(SongId(5)))
    }

    @Test
    fun `no levels or another size gives an empty map`() {
        val noLevels = SoundSpace(longArrayOf(1), 7, FloatArray(7))
        val small = SoundSpace(longArrayOf(1), 1, FloatArray(1), FloatArray(1))

        assertNull(LaneMap.of(noLevels, listOf(song(1)), CONFIG).laneOf(SongId(1)))
        assertNull(LaneMap.of(small, listOf(song(1)), CONFIG).laneOf(SongId(1)))
    }
}

class LaneSeedsTest {
    private val ids = (1L..40L).toList()
    private val space = points(ids.associateWith { (it % 2) + it * 0.001f })
    private val library = ids.map { song(it) }
    private val map: LaneMap = LaneMap.of(space, library, CONFIG)
    private val seeds = LaneSeeds(CONFIG)

    private fun pick(
        lane: Int,
        day: Long,
        events: List<PlayEvent> = emptyList(),
        from: LaneMap = map,
        of: SoundSpace = space,
    ) = seeds.pick(LaneDay(lane, day), ZoneOffset.UTC, from, of, events).map { it.id.value }

    @Test
    fun `the same twice, four of the lane, different by day and lane`() {
        val first = pick(1, 100)

        assertEquals(4, first.toSet().size)
        assertEquals(first, pick(1, 100))
        assertNotEquals(first, pick(1, 101))
        assertTrue(first.all { map.laneOf(SongId(it)) == 1 })
        assertTrue(pick(2, 100).all { map.laneOf(SongId(it)) == 2 })
        assertNotEquals(first.map { it % 2 }, pick(2, 100).map { it % 2 })
    }

    @Test
    fun `enjoyed songs lead, and a play from the day itself changes nothing`() {
        val half = map.songs(1).take(10).map { it.id.value }
        val events = half.take(3).map { play(it, 99 * DAY_MS) }
        val today = half.drop(3).map { play(it, 100 * DAY_MS) }
        val barely = half.drop(3).map { play(it, 0, listenedMs = DURATION / 2 - 1) }

        val picked = pick(1, 100, events)

        assertTrue(picked.take(2).all { it in half.take(3) })
        assertEquals(picked, pick(1, 100, events + today + barely))
    }

    @Test
    fun `copies and isolated songs are skipped`() {
        val copies = (1L..30L).map { song(it, title = if (it <= 26) "Same" else "Song $it") }
        val far = (1L..30L).associateWith { it * 0.001f } + (31L to 9f)
        val wide = points(far + (32L..60L).associateWith { 5f + it * 0.001f })
        val all = copies + (31L..60L).map { song(it) }
        val wideMap = LaneMap.of(wide, all, CONFIG)

        assertEquals(1, pick(1, 100, from = wideMap, of = wide).count { it <= 26 })
        for (day in 0L..30L) assertTrue(31L !in pick(6, day, from = wideMap, of = wide))
    }

    @Test
    fun `a lane under the minimum has no mix`() {
        assertEquals(emptyList<Long>(), pick(3, 100))
    }
}
