package dev.tomasflopes.musicplayer.playback

import androidx.media3.common.Player
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.playback.queue.names
import dev.tomasflopes.musicplayer.playback.queue.refs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PlaybackEngineRefillTest {
    private val seed = RefillSeed.Song(9)

    private fun seeded(names: String): EngineHarness =
        EngineHarness(names).also {
            it.engine.play(
                PlayRequest(
                    refs(names),
                    0,
                    shuffle = false,
                    PlaySource.SEARCH,
                    picked = true,
                    seed = RefillSeed.Song(9),
                ),
            )
        }

    private fun EngineHarness.append(
        names: String,
        epoch: Int = queue.epoch,
        forSeed: RefillSeed = seed,
    ) = engine.appendBatch(refs(names), forSeed, epoch, PlaySource.RADIO)

    @Test
    fun `a batch is appended after the last auto entry`() {
        val harness = seeded("AB")
        harness.startPlaying()

        harness.append("XY")

        assertEquals("ABXY", harness.queue.names())
    }

    @Test
    fun `a batch built for an earlier epoch appends nothing`() {
        val harness = seeded("AB")
        val stale = harness.queue.epoch - 1

        harness.append("XY", epoch = stale)

        assertEquals("AB", harness.queue.names())
    }

    @Test
    fun `a batch for another seed appends nothing`() {
        val harness = seeded("AB")

        harness.append("XY", forSeed = RefillSeed.Song(5))

        assertEquals("AB", harness.queue.names())
    }

    @Test
    fun `a batch is dropped while repeat is on`() {
        val harness = seeded("AB")
        harness.queue.repeatMode = RepeatMode.ALL

        harness.append("XY")

        assertEquals("AB", harness.queue.names())
    }

    @Test
    fun `songs already queued, played ones included, are left out`() {
        val harness = seeded("ABC")
        harness.queue.jumpTo(2)

        harness.append("AXBY")

        assertEquals("ABCXY", harness.queue.names())
    }

    @Test
    fun `a batch of only queued songs changes nothing`() {
        val harness = seeded("AB")

        harness.append("BA")

        assertEquals("AB", harness.queue.names())
    }

    @Test
    fun `an append announces itself so the state republishes`() {
        val harness = seeded("AB")
        harness.startPlaying()
        var announced = 0
        harness.engine.exposed.addListener(
            object : Player.Listener {
                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    announced++
                }
            },
        )

        harness.append("XY")

        assertEquals(1, announced)
    }

    @Test
    fun `playing with a solo seed marks every entry of the queue`() {
        val harness = EngineHarness("A")

        harness.engine.play(
            PlayRequest(refs("A"), 0, shuffle = false, PlaySource.SEARCH, picked = true, seed = RefillSeed.Song(9)),
        )

        assertEquals(seed, harness.queue.refillSignal()?.seed)
        assertEquals(
            listOf<RefillSeed?>(RefillSeed.Song(9)),
            harness.queue
                .snapshot()
                .entries
                .map { it.seed },
        )
    }

    @Test
    fun `removing a lane entry and undoing it keeps its seed`() {
        val lane = RefillSeed.Lane(LaneDay(3, 20_000))
        val harness = EngineHarness("A")
        harness.engine.play(PlayRequest(refs("AB"), 0, false, PlaySource.LANE, picked = true, seed = lane))
        val entry = requireNotNull(harness.queue.entryAt(1))
        val removed =
            RemovedQueueEntry(1, entry.ref, entry.source, false, null, false, 0, true, seed = entry.seed)
        harness.engine.removeFromQueue(1, entry.ref.songId)

        harness.engine.restoreToQueue(removed)

        assertEquals(lane, harness.queue.entryAt(1)?.seed)
    }

    @Test
    fun `a plain play leaves the queue without a seed`() {
        val harness = EngineHarness("A")

        harness.engine.play(PlayRequest(refs("AB"), 0, shuffle = false, PlaySource.ALBUM, picked = true))

        assertNull(harness.queue.refillSignal())
    }
}
