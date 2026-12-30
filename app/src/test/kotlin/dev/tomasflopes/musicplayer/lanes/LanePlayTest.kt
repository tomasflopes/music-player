package dev.tomasflopes.musicplayer.lanes

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.shuffle.BatchOrdering
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.LaneRefillSource
import dev.tomasflopes.musicplayer.refill.refillLibrary
import dev.tomasflopes.musicplayer.refill.refs
import dev.tomasflopes.musicplayer.refill.signal
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class LanePlayTest {
    // The day of the refill library's clock.
    private val now = Instant.parse("2026-11-20T12:00:00Z").toEpochMilli()
    private val day = LaneDay(1, now / 86_400_000)
    private val config = MixConfig(seed = 7)
    private val log = FakeLog()
    private val scores = LaneScoreBoard(log, TasteConfig(), config)
    private val engine = MixEngine(config, ordering = BatchOrdering.Identity)
    private val playback = FakePlaybackController()
    private val shown = mutableListOf<String>()

    private fun start(lanes: Lanes = testLanes(log)) =
        StartLane(
            lanes,
            refillLibrary(laneSongs),
            scores,
            engine,
            config,
            playback,
            object : ShortMessages {
                override fun show(text: String) {
                    shown += text
                }
            },
        )

    private fun source(lanes: Lanes = testLanes(log)) =
        LaneRefillSource(lanes, refillLibrary(laneSongs), scores, engine, config)

    private suspend fun refill(
        of: LaneDay = day,
        queued: LongArray = longArrayOf(1),
        steering: Steering? = null,
    ) = source().batch(signal(RefillSeed.Lane(of), refs(*queued)).copy(steering = steering))

    @Test
    fun `the first batch and three refills hold only lane songs, logged as lane`() =
        runTest {
            start()(day)
            val request = playback.requests.single()
            assertEquals(PlaySource.LANE, request.source)
            assertEquals(day.packed(), request.laneSeed)
            val queued = request.songs.map { it.songId.value }.toMutableList()

            repeat(3) {
                val batch = refill(queued = queued.toLongArray())
                assertEquals(PlaySource.LANE, batch.source)
                queued += batch.songs.map { it.id.value }
            }

            assertEquals(100, queued.toSet().size)
            assertTrue(queued.all { it <= 120 })
        }

    @Test
    fun `a refill builds from the seeds of the queue's own day`() =
        runTest {
            assertNotEquals(refill().songs, refill(LaneDay(1, day.epochDay - 1)).songs)
        }

    @Test
    fun `a song skipped in the lane stays out, the same skips in a mix change nothing`() =
        runTest {
            val plain = refill().songs
            val skipped = plain.first().id

            fun skips(source: PlaySource) =
                (1..4).map {
                    val at = now - it * 3 * 86_400_000L
                    PlayEvent(skipped, at, 1_000, 200_000, EndedBy.SKIPPED, source, StartedBy.AUTO, false)
                }

            log.rows = skips(PlaySource.MIX)
            assertTrue(skipped in refill().songs.map { it.id })

            log.rows = skips(PlaySource.LANE)
            assertTrue(skipped !in refill().songs.map { it.id })
        }

    @Test
    fun `a steered lane may leave the lane and stays in the loudness band`() =
        runTest {
            val batch = refill(steering = Steering(0.8))

            assertTrue(batch.songs.isNotEmpty())
            assertTrue(batch.songs.all { it.id.value > 120 }, "batch: ${batch.songs.map { it.id }}")
            assertEquals(PlaySource.LANE, batch.source)
        }

    @Test
    fun `an unknown lane or another profiler version gives nothing`() =
        runTest {
            assertTrue(refill(LaneDay(9, day.epochDay)).songs.isEmpty())
            val other = testLanes(log, version = 2)
            assertTrue(source(other).batch(signal(RefillSeed.Lane(day), listOf())).songs.isEmpty())

            start(other)(day)

            assertTrue(playback.requests.isEmpty())
            assertEquals(listOf(StartLane.NO_SONGS), shown)
        }

    @Test
    fun `an anchor stands in for the seeds`() =
        runTest {
            val batch = refill(queued = longArrayOf(160), steering = Steering(0.8, SongId(160)))

            assertEquals(
                159L,
                batch.songs
                    .first()
                    .id.value,
            )
        }
}
