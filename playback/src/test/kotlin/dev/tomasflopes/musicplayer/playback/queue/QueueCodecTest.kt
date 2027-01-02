package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.random.Random

class QueueCodecTest {
    private fun ref(
        id: Long,
        artist: Long = id % 3,
    ) = SongRef(SongId(id), ArtistId(artist))

    private fun saved(): SavedQueue {
        val list = (1L..6L).map(::ref)
        val entries =
            listOf(
                QueueEntry(list[3], PlaySource.SHUFFLE_ALL, manual = false),
                QueueEntry(list[0], PlaySource.SHUFFLE_ALL, manual = false),
                QueueEntry(list[5], PlaySource.QUEUE, manual = true),
                QueueEntry(list[1], PlaySource.SHUFFLE_ALL, manual = false),
                QueueEntry(ref(99, artist = 7), PlaySource.QUEUE, manual = true),
            )
        return SavedQueue(QueueSnapshot(entries, list, 2, shuffled = true, repeatMode = RepeatMode.ALL), 42_123L)
    }

    @Test
    fun `a saved queue survives the round trip untouched`() {
        val original = saved()

        assertEquals(original, QueueCodec.decode(QueueCodec.encode(original)))
    }

    @Test
    fun `the playlist an entry came from survives the round trip`() {
        val list = (1L..4L).map(::ref)
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.PLAYLIST, manual = false, playlistId = 7L),
                QueueEntry(list[1], PlaySource.PLAYLIST, manual = false, playlistId = 7L),
                QueueEntry(list[2], PlaySource.QUEUE, manual = true),
                QueueEntry(list[3], PlaySource.ALBUM, manual = false, playlistId = 1_000_000_000_000L),
            )
        val original = SavedQueue(QueueSnapshot(entries, list, 1, shuffled = false, repeatMode = RepeatMode.OFF), 5L)

        val decoded = QueueCodec.decode(QueueCodec.encode(original))

        assertEquals(original, decoded)
        assertEquals(listOf(7L, 7L, null, 1_000_000_000_000L), decoded?.snapshot?.entries?.map { it.playlistId })
    }

    @Test
    fun `a queue saved before solo seeds were stored is ignored`() {
        assertEquals(6, QueueCodec.VERSION)
        assertNull(QueueCodec.decode(withVersion(QueueCodec.encode(saved()), 3)))
    }

    @Test
    fun `the solo seed survives the round trip on every auto entry and never on a manual one`() {
        val list = (1L..4L).map(::ref)
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.SEARCH, manual = false, seed = RefillSeed.Song(77)),
                QueueEntry(list[1], PlaySource.QUEUE, manual = true),
                QueueEntry(list[2], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(77)),
                QueueEntry(list[3], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(1_000_000_000_000)),
            )
        val original = SavedQueue(QueueSnapshot(entries, list, 0, shuffled = false, repeatMode = RepeatMode.OFF), 5L)

        val decoded = QueueCodec.decode(QueueCodec.encode(original))

        assertEquals(original, decoded)
        val solo = RefillSeed.Song(77)
        assertEquals(
            listOf(solo, null, solo, RefillSeed.Song(1_000_000_000_000)),
            decoded?.snapshot?.entries?.map { it.seed },
        )
    }

    @Test
    fun `mix and solo seeds and a playlist can share a queue`() {
        val list = (1L..3L).map(::ref)
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(3)),
                QueueEntry(list[1], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(8)),
                QueueEntry(list[2], PlaySource.PLAYLIST, manual = false, playlistId = 9L),
            )
        val original = SavedQueue(QueueSnapshot(entries, list, 2, shuffled = false, repeatMode = RepeatMode.OFF), 0L)

        assertEquals(original, QueueCodec.decode(QueueCodec.encode(original)))
    }

    @Test
    fun `the mix an entry came from survives the round trip next to its playlist`() {
        val list = (1L..4L).map(::ref)
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(3)),
                QueueEntry(list[1], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(3)),
                QueueEntry(list[2], PlaySource.QUEUE, manual = true),
                QueueEntry(
                    list[3],
                    PlaySource.PLAYLIST,
                    manual = false,
                    playlistId = 9L,
                    seed = RefillSeed.Mix(1_000_000_000_000),
                ),
            )
        val original = SavedQueue(QueueSnapshot(entries, list, 1, shuffled = false, repeatMode = RepeatMode.OFF), 5L)

        val decoded = QueueCodec.decode(QueueCodec.encode(original))

        assertEquals(original, decoded)
        assertEquals(listOf(3L, 3L, null, 1_000_000_000_000L), decoded?.snapshot?.entries?.map { it.mixId })
        assertEquals(listOf(null, null, null, 9L), decoded?.snapshot?.entries?.map { it.playlistId })
    }

    @Test
    fun `every repeat mode and the unshuffled state round trip`() {
        RepeatMode.entries.forEach { mode ->
            val snapshot = saved().snapshot.copy(shuffled = false, repeatMode = mode)
            val original = SavedQueue(snapshot, 0L)

            assertEquals(original, QueueCodec.decode(QueueCodec.encode(original)))
        }
    }

    @Test
    fun `lane seeds survive the round trip`() {
        val list = (1L..3L).map(::ref)
        val lane = RefillSeed.Lane(LaneDay(4, 20_000))
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.LANE, manual = false, seed = lane),
                QueueEntry(list[1], PlaySource.QUEUE, manual = true),
                QueueEntry(list[2], PlaySource.LANE, manual = false, seed = RefillSeed.Lane(LaneDay(4, 20_001))),
            )
        val original = SavedQueue(QueueSnapshot(entries, list, 0, shuffled = false, repeatMode = RepeatMode.OFF), 5L)

        val decoded = QueueCodec.decode(QueueCodec.encode(original))

        assertEquals(original, decoded)
        assertEquals(
            lane,
            decoded
                ?.snapshot
                ?.entries
                ?.first()
                ?.seed,
        )
    }

    @Test
    fun `a style seed survives the round trip and an unknown id is dropped`() {
        val list = (1L..2L).map(::ref)
        val style = RefillSeed.Lane(LaneDay(30, 20_000))
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.STYLE_MIX, manual = false, seed = style),
                QueueEntry(list[1], PlaySource.STYLE_MIX, manual = false, seed = RefillSeed.Lane(LaneDay(31, 20_000))),
            )
        val original = SavedQueue(QueueSnapshot(entries, list, 0, shuffled = false, repeatMode = RepeatMode.OFF), 5L)

        val decoded = requireNotNull(QueueCodec.decode(QueueCodec.encode(original))).snapshot.entries

        assertEquals(listOf(style, null), decoded.map { it.seed })
        assertEquals(entries.map { it.ref }, decoded.map { it.ref })
    }

    @Test
    fun `a version 4 file still decodes in full`() {
        val bytes = requireNotNull(javaClass.getResourceAsStream("/queue-v4.bin")).readBytes()
        val list = (1L..5L).map(::ref)
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.PLAYLIST, manual = false, playlistId = 7L),
                QueueEntry(list[1], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(3)),
                QueueEntry(list[2], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(8)),
                QueueEntry(list[3], PlaySource.QUEUE, manual = true),
                QueueEntry(list[4], PlaySource.ALBUM, manual = false),
            )
        val expected = QueueSnapshot(entries, list, 2, shuffled = true, repeatMode = RepeatMode.ALL)

        assertEquals(SavedQueue(expected, 42_123L), QueueCodec.decode(bytes))
    }

    @Test
    fun `an empty queue round trips`() {
        val empty = SavedQueue(QueueSnapshot(emptyList(), emptyList(), -1, false, RepeatMode.OFF), 0L)

        assertEquals(empty, QueueCodec.decode(QueueCodec.encode(empty)))
    }

    @Test
    fun `nothing that is not a saved queue decodes`() {
        assertNull(QueueCodec.decode(ByteArray(0)))
        assertNull(QueueCodec.decode(ByteArray(3)))
        assertNull(QueueCodec.decode(Random(1).nextBytes(500)))
        assertNull(QueueCodec.decode("not a queue at all, just some text".toByteArray()))
    }

    @Test
    fun `a file cut short never decodes`() {
        val bytes = QueueCodec.encode(saved())

        (0 until bytes.size).forEach { length ->
            assertNull(QueueCodec.decode(bytes.copyOf(length)), "cut at $length")
        }
    }

    @Test
    fun `one flipped byte anywhere is caught`() {
        val bytes = QueueCodec.encode(saved())

        bytes.indices.forEach { at ->
            val damaged = bytes.copyOf().also { it[at] = (it[at].toInt() xor 0x5A).toByte() }
            assertNull(QueueCodec.decode(damaged), "flipped byte $at")
        }
    }

    @Test
    fun `a state written by another version is ignored, not guessed at`() {
        val bytes = QueueCodec.encode(saved())

        listOf(0, 1, 2, 3, QueueCodec.VERSION + 1, 99).forEach { version ->
            assertNull(QueueCodec.decode(withVersion(bytes, version)), "version $version")
        }
        assertNotNull(QueueCodec.decode(withVersion(bytes, QueueCodec.VERSION)))
    }

    private fun withVersion(
        bytes: ByteArray,
        version: Int,
    ): ByteArray {
        val copy = bytes.copyOf()
        ByteBuffer.wrap(copy).putInt(VERSION_OFFSET, version)
        val body = copy.size - CHECKSUM_BYTES
        val crc = CRC32().apply { update(copy, 0, body) }.value.toInt()
        ByteBuffer.wrap(copy).putInt(body, crc)
        return copy
    }

    private companion object {
        const val VERSION_OFFSET = 4
        const val CHECKSUM_BYTES = 4
    }
}
