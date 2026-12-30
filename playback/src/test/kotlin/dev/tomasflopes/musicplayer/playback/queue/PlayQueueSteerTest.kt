package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class PlayQueueSteerTest {
    private val tapped = Steering(0.3)
    private val solo = RefillSeed.Song('A'.code.toLong())

    private fun PlayQueue.steer(
        names: String,
        seed: RefillSeed = solo,
        source: PlaySource = PlaySource.RADIO,
        to: Steering = tapped,
    ) = replaceUpcoming(refs(names), source, seed, to)

    private fun PlayQueue.entries() = snapshot().entries

    /** A playlist on its second song with M queued by hand: A [B] M C D. */
    private fun playlist() =
        PlayQueue(ReverseShuffle, Random(1)).apply {
            replace(refs("ABCD"), 1, PlaySource.PLAYLIST, shuffled = false, playlistId = 5)
            playNext(refs("M"))
        }

    @Test
    fun `played, current and hand-queued songs stay and the rest is swapped`() {
        val queue = playlist()

        assertTrue(queue.steer("XY"))

        assertEquals("ABMXY", queue.names())
        assertEquals(1, queue.index)
        assertEquals(tapped, queue.steering)
    }

    @Test
    fun `the new songs are radio with the seed and no playlist`() {
        val queue = playlist()

        queue.steer("XY")

        queue.entries().takeLast(2).forEach {
            assertEquals(PlaySource.RADIO, it.source)
            assertEquals(solo, it.refillSeed)
            assertNull(it.playlistId)
            assertFalse(it.manual)
        }
        assertEquals(5L, queue.entries().first().playlistId)
    }

    @Test
    fun `a mix stays the mix`() {
        val queue = PlayQueue(ReverseShuffle, Random(1))
        queue.replace(refs("ABC"), 0, PlaySource.MIX, shuffled = false, mixId = 4)

        assertEquals(RefillSeed.Mix(4), queue.steerSignal()!!.seed)
        queue.steer("XY", RefillSeed.Mix(4), PlaySource.MIX)

        queue.entries().forEach {
            assertEquals(PlaySource.MIX, it.source)
            assertEquals(4L, it.mixId)
        }
    }

    @Test
    fun `the steer signal counts only the songs that stay and seeds from the current song`() {
        val queue = playlist()

        val signal = queue.steerSignal()!!

        assertEquals(refs("ABM"), signal.queued)
        assertEquals(RefillSeed.Song('B'.code.toLong()), signal.seed)
        assertEquals(queue.epoch, signal.epoch)
    }

    @Test
    fun `there is a steer signal with repeat on and none for an empty queue`() {
        val queue = queue("AB")
        queue.repeatMode = RepeatMode.ALL

        assertEquals(refs("A"), queue.steerSignal()!!.queued)
        assertNull(PlayQueue(ReverseShuffle, Random(1)).steerSignal())
    }

    @Test
    fun `dropped songs may come back and kept ones are not added twice`() {
        val queue = playlist()

        queue.steer("MACX")

        assertEquals("ABMCX", queue.names())
    }

    @Test
    fun `a batch of songs that all stay changes nothing`() {
        val queue = playlist()
        val before = queue.epoch

        assertFalse(queue.steer("AB"))

        assertEquals("ABMCD", queue.names())
        assertEquals(before, queue.epoch)
        assertNull(queue.steering)
    }

    @Test
    fun `steering and its undo move the epoch, and the refill signal carries the level`() {
        val queue = playlist()
        val before = queue.epoch

        queue.steer("XY")

        assertEquals(before + 1, queue.epoch)
        assertEquals(tapped, queue.refillSignal()!!.steering)
        queue.undoReplaceUpcoming()
        assertEquals(before + 2, queue.epoch)
    }

    @Test
    fun `turning shuffle off after steering keeps the new songs`() {
        val queue = queue("ABCD", shuffled = true, source = PlaySource.SONGS)
        queue.steer("XY")

        queue.setShuffled(false)

        assertEquals("AXY", queue.names())
    }

    @Test
    fun `undo puts the old tail back with its labels and the old steering`() {
        val queue = playlist()
        queue.steer("XY")
        queue.steer("Z", to = Steering(0.1))

        assertTrue(queue.undoReplaceUpcoming())

        assertEquals("ABMXY", queue.names())
        assertEquals(tapped, queue.steering)
        assertFalse(queue.undoReplaceUpcoming(), "only one step")
    }

    @Test
    fun `undo after a steered song has played leaves it played`() {
        val queue = playlist()
        queue.steer("XY")
        queue.next() // M
        queue.next() // X

        queue.undoReplaceUpcoming()

        assertEquals("ABMXCD", queue.names())
        assertEquals('X', queue.current!!.name)
        assertNull(queue.steering)
        assertEquals(5L, queue.entries().last().playlistId)
        queue.setShuffled(true)
        queue.setShuffled(false)
        assertEquals("CD", queue.names().takeLast(2))
    }

    @Test
    fun `a new queue clears the steering and its undo`() {
        val replaced = playlist().apply { steer("XY") }
        val restored = playlist().apply { steer("XY") }

        replaced.replace(refs("EF"), 0, PlaySource.ALBUM, false)
        restored.restore(restored.snapshot())

        listOf(replaced, restored).forEach {
            assertNull(it.steering)
            assertFalse(it.undoReplaceUpcoming())
        }
    }

    @Test
    fun `a pruned queue keeps the steering and prunes what undo brings back`() {
        val queue = playlist()
        queue.steer("XY")
        val left = "ABMDXY".map { SongId(it.code.toLong()) }.toSet()

        queue.pruneSteerUndo(left)
        queue.prune(queue.snapshot())

        assertEquals(tapped, queue.steering)
        queue.undoReplaceUpcoming()
        assertEquals("ABMD", queue.names())
    }

    private fun PlayQueue.sorted() = names().toList().sorted().joinToString("")

    @Test
    fun `undo brings back a song whose hand-queued copy played before the tap`() {
        val queue = queue("ABCD")
        queue.playNext(refs("D"))
        queue.next()
        queue.steer("XY")

        queue.undoReplaceUpcoming()

        assertEquals("ADBCD", queue.names())
        assertEquals(1, queue.index)
    }

    @Test
    fun `undo after previous keeps the song that was playing at the tap`() {
        val queue = queue("ABCD")
        queue.next()
        queue.next()
        queue.steer("XY")
        queue.previous()

        queue.undoReplaceUpcoming()

        assertEquals("ABCD", queue.names())
        assertEquals('B', queue.current!!.name)
    }

    @Test
    fun `undo two songs later leaves them played and returns the rest`() {
        val queue = queue("ABC")
        queue.steer("XYZ")
        queue.next()
        queue.next()

        queue.undoReplaceUpcoming()

        assertEquals("AXYBC", queue.names())
        assertEquals('Y', queue.current!!.name)
    }

    @Test
    fun `undo keeps a song queued by hand after the tap`() {
        val queue = queue("ABC")
        queue.steer("XY")
        queue.playNext(refs("M"))

        queue.undoReplaceUpcoming()

        assertEquals("AMBC", queue.names())
    }

    @Test
    fun `undo with shuffle turned on since shuffles what comes back`() {
        val queue = queue("ABCD")
        queue.steer("XY")
        queue.setShuffled(true)

        queue.undoReplaceUpcoming()

        assertEquals("ADCB", queue.names())
        queue.setShuffled(false)
        assertEquals("ABCD", queue.names())
    }

    @Test
    fun `undo with shuffle turned off since returns the songs in list order`() {
        val queue = queue("ABCD", shuffled = true)
        queue.steer("XY")
        queue.setShuffled(false)

        queue.undoReplaceUpcoming()

        assertEquals("ABCD", queue.names())
    }

    @Test
    fun `no song is lost or doubled when shuffle changes between the tap and the undo`() {
        listOf(true, false).forEach { shuffled ->
            val queue = queue("ABCDE", shuffled = shuffled)
            queue.next()
            queue.next()
            queue.steer("XYA")
            queue.next()
            queue.setShuffled(!shuffled)

            queue.undoReplaceUpcoming()

            val played =
                queue
                    .snapshot()
                    .entries
                    .take(queue.index + 1)
                    .map { it.name }
            assertTrue("ABCDE".all { name -> queue.names().count { it == name } == 1 }, "${queue.names()} $played")
        }
    }

    @Test
    fun `removing a song ends the undo, so the removed song does not come back`() {
        val queue = queue("ABCD")
        queue.next()
        queue.steer("XY")

        queue.remove(0)

        assertFalse(queue.canUndoSteer)
        assertEquals("BXY", queue.names())
    }

    @Test
    fun `a removed song that the tap picks again is there once after unshuffling`() {
        val queue = queue("ABC", shuffled = true)
        queue.remove(queue.names().indexOf('C'))

        queue.steer("CXY")
        queue.setShuffled(false)

        assertEquals("ACXY", queue.names())
    }
}
