package dev.tomasflopes.musicplayer.playback

import androidx.media3.common.Player
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.playback.queue.QueueEntry
import dev.tomasflopes.musicplayer.playback.queue.QueueSnapshot
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.playback.queue.SavedQueue
import dev.tomasflopes.musicplayer.playback.queue.names
import dev.tomasflopes.musicplayer.playback.queue.ref
import dev.tomasflopes.musicplayer.playback.queue.refs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Songs that leave the library while their queue is live (ADR 0146). */
class PlaybackEngineLibraryChangeTest {
    private val gone = mutableSetOf<SongId>()

    /** A queue restored on [names], so the player holds its window: parked and paused on place [at]. */
    private fun harness(
        names: String,
        at: Int = 0,
    ): EngineHarness {
        val snapshot = QueueSnapshot(entries(names), refs(names), at, shuffled = false, RepeatMode.OFF)
        val harness =
            EngineHarness(
                "",
                store = FixedQueueStore(SavedQueue(snapshot, 0L)),
                inLibrary = { it !in gone },
                tracksItems = true,
            )
        harness.engine.restore()
        return harness
    }

    private fun entries(names: String) = refs(names).map { QueueEntry(it, PlaySource.ALBUM, manual = false) }

    private fun EngineHarness.play() {
        state.playing = true
        state.listener?.onIsPlayingChanged(true)
    }

    private fun EngineHarness.leaves(names: String) {
        gone += refs(names).map { it.songId }
        engine.libraryChanged()
    }

    private fun EngineHarness.current() =
        queue.current
            ?.ref
            ?.songId

    private fun EngineHarness.pause() {
        state.playing = false
        state.listener?.onIsPlayingChanged(false)
    }

    private fun EngineHarness.touched(prefix: String) = state.calls.any { it.startsWith(prefix) }

    /** The current song, place [at] of [names], was played for [listenedMs] and then paused. */
    private fun pausedOn(
        names: String,
        at: Int = 0,
        listenedMs: Long = 5_000L,
    ): EngineHarness {
        val harness = harness(names, at)
        harness.play()
        harness.time += listenedMs
        harness.pause()
        harness.state.calls.clear()
        return harness
    }

    @Test
    fun `the paused current song leaves and the next one takes over, still paused`() {
        val harness = pausedOn("ABC")

        harness.leaves("A")

        assertEquals("BC", harness.queue.names())
        assertEquals(ref('B').songId, harness.current())
        assertEquals(2, harness.state.itemCount)
        assertTrue(harness.touched("setMediaItems"))
        assertTrue(harness.touched("pause"))
        assertFalse(harness.touched("play["))
    }

    @Test
    fun `the last song of the queue leaves and the one before takes over`() {
        val harness = pausedOn("ABC", at = 2)

        harness.leaves("C")

        assertEquals("AB", harness.queue.names())
        assertEquals(ref('B').songId, harness.current())
        assertFalse(harness.touched("play["))
    }

    @Test
    fun `the only song leaves and the queue ends up empty`() {
        val harness = pausedOn("A")

        harness.leaves("A")

        assertEquals(0, harness.queue.size)
        assertNull(harness.queue.current)
        assertEquals(0, harness.state.itemCount)
        assertFalse(harness.touched("play["))
    }

    @Test
    fun `a song before the current one leaves without touching what is current`() {
        val harness = pausedOn("ABC", at = 1)

        harness.leaves("A")

        assertEquals("BC", harness.queue.names())
        assertEquals(ref('B').songId, harness.current())
        assertFalse(harness.touched("setMediaItems"))
        assertTrue(harness.history.events.isEmpty())
    }

    @Test
    fun `a song after the current one leaves while it plays`() {
        val harness = harness("ABC")
        harness.play()
        harness.state.calls.clear()

        harness.leaves("B")

        assertEquals("AC", harness.queue.names())
        assertFalse(harness.touched("setMediaItems"))
        assertFalse(harness.touched("pause"))
    }

    @Test
    fun `a hand-queued song that survives stays and takes over`() {
        val harness = pausedOn("ABC")
        harness.engine.addToQueue(refs("D"))

        harness.leaves("A")

        assertEquals("DBC", harness.queue.names())
        assertTrue(harness.queue.current!!.manual)
    }

    @Test
    fun `a hand-queued song that left the library goes too`() {
        val harness = pausedOn("ABC")
        harness.engine.addToQueue(refs("D"))

        harness.leaves("D")

        assertEquals("ABC", harness.queue.names())
    }

    @Test
    fun `the shuffle order stays`() {
        val harness = harness("ABCDE")
        harness.engine.setShuffle(true)
        val before = harness.queue.names()

        harness.leaves("C")

        assertEquals(before.replace("C", ""), harness.queue.names())
        assertEquals(4, harness.state.itemCount)
        assertTrue(harness.queue.shuffled)
    }

    @Test
    fun `a paused song that leaves is logged once as stopped with what was heard`() {
        val harness = pausedOn("ABC", listenedMs = 7_000L)

        harness.leaves("A")

        val row = harness.history.events.single()
        assertEquals(EndedBy.STOPPED, row.endedBy)
        assertEquals(7_000L, row.listenedMs)
    }

    @Test
    fun `the song that takes over gets no row until the owner plays it`() {
        val harness = pausedOn("ABC")

        harness.leaves("A")
        harness.leaves("B")

        assertEquals(listOf(ref('A').songId), harness.history.events.map { it.songId })
    }

    @Test
    fun `an audibly playing song is not cut off, and leaves once it is no longer current`() {
        val harness = harness("ABC")
        harness.play()
        harness.state.calls.clear()

        harness.leaves("A")

        assertEquals("ABC", harness.queue.names())
        assertFalse(harness.touched("pause"))
        assertFalse(harness.touched("setMediaItems"))

        harness.engine.next()

        assertEquals("BC", harness.queue.names())
        assertEquals(ref('B').songId, harness.current())
    }

    @Test
    fun `a playing song that was deleted can still be paused`() {
        val harness = harness("ABC")
        harness.play()
        harness.leaves("A")

        harness.pause()

        assertEquals(ref('A').songId, harness.current())
    }

    @Test
    fun `an empty library, as before the first scan or with storage away, changes nothing`() {
        val harness = pausedOn("ABC")

        harness.leaves("ABCDEFGHIJKLMNOPQRSTUVWXYZ")

        assertEquals("ABC", harness.queue.names())
        assertFalse(harness.touched("setMediaItems"))
        assertTrue(harness.history.events.isEmpty())
    }

    @Test
    fun `repeat all with every queued song gone does not start playing`() {
        val harness = pausedOn("AB")
        harness.engine.setRepeat(RepeatMode.ALL)

        harness.leaves("AB")

        assertEquals(0, harness.queue.size)
        assertFalse(harness.touched("play["))
    }

    @Test
    fun `the last queued song ending after it was deleted leaves the queue`() {
        val harness = harness("AB", at = 1)
        harness.play()
        harness.leaves("B")

        harness.state.playbackState = Player.STATE_ENDED
        harness.state.listener?.onPlaybackStateChanged(Player.STATE_ENDED)

        assertEquals("A", harness.queue.names())
    }
}
