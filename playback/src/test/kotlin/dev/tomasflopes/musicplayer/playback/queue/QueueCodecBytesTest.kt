package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QueueCodecBytesTest {
    private fun ref(
        id: Long,
        artist: Long = id % 3,
    ) = SongRef(SongId(id), ArtistId(artist))

    private val list = (1L..6L).map(::ref)

    private fun saved(): SavedQueue {
        val later = RefillSeed.Lane(LaneDay(4, 20_001))
        val earlier = RefillSeed.Lane(LaneDay(2, 20_000))
        val entries =
            listOf(
                QueueEntry(list[4], PlaySource.PLAYLIST, manual = false, playlistId = 30L, seed = RefillSeed.Mix(12)),
                QueueEntry(list[1], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(12)),
                QueueEntry(list[0], PlaySource.PLAYLIST, manual = false, playlistId = 5L),
                QueueEntry(list[2], PlaySource.QUEUE, manual = true),
                QueueEntry(list[5], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(90)),
                QueueEntry(list[3], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(7)),
                QueueEntry(list[4], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(90)),
                QueueEntry(list[1], PlaySource.LANE, manual = false, seed = later),
                QueueEntry(list[0], PlaySource.LANE, manual = false, seed = earlier),
                QueueEntry(list[2], PlaySource.LANE, manual = false, seed = later),
                QueueEntry(list[5], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(3)),
                QueueEntry(list[3], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(12)),
                QueueEntry(ref(99, artist = 7), PlaySource.QUEUE, manual = true),
            )
        return SavedQueue(QueueSnapshot(entries, list, 3, shuffled = true, repeatMode = RepeatMode.ALL), 42_123L)
    }

    private fun savedWithArtistMixes(): SavedQueue {
        val entries =
            saved().snapshot.entries +
                listOf(
                    QueueEntry(list[0], PlaySource.ARTIST_MIX, manual = false, seed = RefillSeed.ArtistMix(2)),
                    QueueEntry(list[1], PlaySource.ARTIST_MIX, manual = false, seed = RefillSeed.ArtistMix(7)),
                )
        return saved().copy(snapshot = saved().snapshot.copy(entries = entries))
    }

    @Test
    fun `a queue encodes to the same bytes as before`() {
        assertEquals(VERSION_6, hex(QueueCodec.encode(savedWithArtistMixes())))
    }

    @Test
    fun `the fixed bytes decode to the same queue`() {
        assertEquals(savedWithArtistMixes(), QueueCodec.decode(bytes(VERSION_6)))
    }

    @Test
    fun `a version 5 file decodes to the same queue`() {
        assertEquals(saved(), QueueCodec.decode(bytes(VERSION_5)))
    }

    @Test
    fun `a version 4 file decodes to the same queue`() {
        val entries =
            listOf(
                QueueEntry(list[0], PlaySource.PLAYLIST, manual = false, playlistId = 7L),
                QueueEntry(list[1], PlaySource.MIX, manual = false, seed = RefillSeed.Mix(3)),
                QueueEntry(list[2], PlaySource.RADIO, manual = false, seed = RefillSeed.Song(8)),
                QueueEntry(list[3], PlaySource.QUEUE, manual = true),
                QueueEntry(list[4], PlaySource.ALBUM, manual = false),
            )
        val expected = QueueSnapshot(entries, list.take(5), 2, shuffled = true, repeatMode = RepeatMode.ALL)

        assertEquals(SavedQueue(expected, 42_123L), QueueCodec.decode(bytes(VERSION_4)))
    }

    @Test
    fun `a stored entry with several ids follows the mix, then the song, then the lane`() {
        val decoded = requireNotNull(QueueCodec.decode(bytes(SEVERAL_IDS)))

        assertEquals(
            listOf(RefillSeed.Mix(3), RefillSeed.Song(8), RefillSeed.Lane(LaneDay(4, 20_000)), null),
            decoded.snapshot.entries.map { it.seed },
        )
    }

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    private fun bytes(hex: String) = hex.chunked(2).map { it.toInt(HEX).toByte() }.toByteArray()

    private companion object {
        const val HEX = 16
        const val VERSION_6 =
            "4d50515300000006000000070000000000000005000000000000000200000000000000020000000000000002" +
                "0000000000000001000000000000000100000000000000030000000000000000000000000000000600000000" +
                "0000000000000000000000040000000000000001000000000000006300000000000000070000000608706c61" +
                "796c697374036d697805717565756505726164696f046c616e650a6172746973745f6d697800000002000000" +
                "000000001e000000000000000500000002000000000000000c00000000000000030000000200000000000000" +
                "5a00000000000000070000000200000000004e210400000000004e2002000000020000000000000002000000" +
                "00000000070000000f00000000000000000000ffffffffffff000000010100ffff0000ffffffffffff000000" +
                "0200000001ffffffffffffffff000000030201ffffffffffffffffffff000000040300ffffffff0000ffffff" +
                "ff000000050300ffffffff0001ffffffff000000000300ffffffff0000ffffffff000000010400ffffffffff" +
                "ff0000ffff000000020400ffffffffffff0001ffff000000030400ffffffffffff0000ffff000000040100ff" +
                "ff0001ffffffffffff000000050100ffff0000ffffffffffff000000060201ffffffffffffffffffff000000" +
                "020500ffffffffffffffff0000000000010500ffffffffffffffff0001000000060000000200000001000000" +
                "03000000050000000000000004000000030101000000000000a48bc6958230"
        const val VERSION_5 =
            "4d50515300000005000000070000000000000005000000000000000200000000000000020000000000000002" +
                "0000000000000001000000000000000100000000000000030000000000000000000000000000000600000000" +
                "0000000000000000000000040000000000000001000000000000006300000000000000070000000508706c61" +
                "796c697374036d697805717565756505726164696f046c616e6500000002000000000000001e000000000000" +
                "000500000002000000000000000c000000000000000300000002000000000000005a00000000000000070000" +
                "000200000000004e210400000000004e20020000000d00000000000000000000ffffffff000000010100ffff" +
                "0000ffffffff0000000200000001ffffffffffff000000030201ffffffffffffffff000000040300ffffffff" +
                "0000ffff000000050300ffffffff0001ffff000000000300ffffffff0000ffff000000010400ffffffffffff" +
                "0000000000020400ffffffffffff0001000000030400ffffffffffff0000000000040100ffff0001ffffffff" +
                "000000050100ffff0000ffffffff000000060201ffffffffffffffff00000006000000020000000100000003" +
                "000000050000000000000004000000030101000000000000a48b7c4594ec"
        const val VERSION_4 =
            "4d50515300000004000000050000000000000001000000000000000100000000000000020000000000000002" +
                "0000000000000003000000000000000000000000000000040000000000000001000000000000000500000000" +
                "000000020000000508706c61796c697374036d697805726164696f05717565756505616c62756d0000000100" +
                "00000000000007000000010000000000000003000000010000000000000008000000050000000000000000ff" +
                "ffffff000000010100ffff0000ffff000000020200ffffffff0000000000030301ffffffffffff0000000404" +
                "00ffffffffffff000000050000000000000001000000020000000300000004000000020101000000000000a4" +
                "8b369fc548"
        const val SEVERAL_IDS =
            "4d50515300000005000000040000000000000001000000000000000100000000000000020000000000000002" +
                "000000000000000300000000000000000000000000000004000000000000000100000004036d697805726164" +
                "696f046c616e6508646973636f76657200000000000000010000000000000003000000010000000000000008" +
                "0000000200000000004e2004000000000000000000000004000000000000ffff000000000000000000010100" +
                "ffffffff00000000000000020200ffffffffffff0000000000030300ffffffffffff00010000000400000000" +
                "00000001000000020000000300000000000000000000000000056b92cb27"
    }
}
