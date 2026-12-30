package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.playback.crossfade.FakeCrossfadeEngine
import dev.tomasflopes.musicplayer.playback.queue.names
import dev.tomasflopes.musicplayer.playback.queue.ref
import dev.tomasflopes.musicplayer.playback.queue.refs
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlaybackEngineSteerTest {
    private val fake = FakeCrossfadeEngine()
    private val seed = RefillSeed.Mix(4)
    private var left: Set<Char> = ('A'..'Z').toSet()

    /** A mix of ABC playing its first song. */
    private fun playing(): EngineHarness {
        val harness =
            EngineHarness(
                "ABC",
                crossfade = fake,
                crossfadeSettings = { CrossfadeSettings(enabled = true) },
                inLibrary = { id: SongId -> id.value.toInt().toChar() in left },
            )
        harness.engine.play(PlayRequest(refs("ABC"), 0, false, PlaySource.MIX, picked = true, mixId = 4))
        harness.state.playing = true
        harness.state.listener?.onIsPlayingChanged(true)
        return harness
    }

    private fun EngineHarness.steer(
        names: String,
        epoch: Int = queue.epoch,
    ) = engine.steer(refs(names), seed, PlaySource.MIX, Steering(0.3), epoch)

    @Test
    fun `the current song plays on and nothing is logged at the tap`() {
        val h = playing()
        h.state.position = 12_000
        val calls = h.state.calls.size

        h.steer("XY")

        assertEquals("AXY", h.queue.names())
        assertTrue(h.history.events.isEmpty())
        val since = h.state.calls.drop(calls)
        assertTrue(since.none { it.startsWith("setMediaItem") || it.startsWith("seek") }, "calls: $since")
    }

    @Test
    fun `the rows after a steer are the mix's`() {
        val h = playing()
        h.steer("XY")

        h.engine.next()
        h.engine.next()

        val skipped = h.history.events.last()
        assertEquals(ref('X').songId, skipped.songId)
        assertEquals(PlaySource.MIX, skipped.source)
        assertEquals(4L, skipped.mixId)
    }

    @Test
    fun `a stale steer and a refill built before the steer are dropped`() {
        val h = playing()
        val old = h.queue.epoch

        h.steer("XY", epoch = old - 1)
        assertEquals("ABC", h.queue.names())
        h.steer("XY")
        h.engine.appendBatch(refs("Z"), seed, old, PlaySource.MIX)

        assertEquals("AXY", h.queue.names())
    }

    @Test
    fun `undo swaps the old songs back`() {
        val h = playing()
        h.steer("XY")

        h.engine.undoSteer()
        h.engine.undoSteer()

        assertEquals("ABC", h.queue.names())
    }

    @Test
    fun `a steer during a fade does not cut it and the incoming row keeps its listening time`() {
        val h = playing()
        h.time += 6_000
        h.secondState.itemCount = 1
        h.secondState.playing = true
        runBlocking { fake.host.fadeStarted(h.secondPlayer) }
        val before = fake.invalidations

        h.steer("XY")
        assertEquals(before, fake.invalidations)
        h.time += 4_000
        runBlocking { fake.host.fadeFinished() }
        h.time += 3_000
        h.engine.next()

        assertEquals("ABXY", h.queue.names())
        assertEquals(3_000L, h.history.events[1].listenedMs)
    }

    @Test
    fun `a song deleted from the library leaves the songs an undo brings back`() {
        val h = playing()
        h.steer("XY")
        left = left - 'B'

        h.engine.libraryChanged()
        h.engine.undoSteer()

        assertEquals("AC", h.queue.names())
    }
}
