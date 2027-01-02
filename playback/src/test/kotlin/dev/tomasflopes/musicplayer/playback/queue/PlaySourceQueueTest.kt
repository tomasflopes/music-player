package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.shuffle.ShuffleStrategy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.random.Random

class PlaySourceQueueTest {
    private val forArtists = ShuffleStrategy { items, _ -> items.sortedBy { it.songId.value } }
    private val forRecentlyAdded = ShuffleStrategy { items, _ -> items.sortedByDescending { it.songId.value } }

    @Test
    fun `each source is shuffled by its own strategy`() {
        val expected =
            mapOf(
                PlaySource.SHUFFLE_ALL to "bac",
                PlaySource.ARTIST_SHUFFLE to "abc",
                PlaySource.SEARCH to "bac",
                PlaySource.ALBUM to "bac",
                PlaySource.FOLDER to "bac",
                PlaySource.RECENTLY_ADDED to "cba",
                PlaySource.MIX to "bac",
                PlaySource.RADIO to "bac",
                PlaySource.DISCOVER to "bac",
                PlaySource.REWIND to "bac",
                PlaySource.TOP100 to "bac",
                PlaySource.PLAYLIST to "bac",
                PlaySource.QUEUE to "bac",
                PlaySource.SONGS to "bac",
                PlaySource.ARTIST to "abc",
                PlaySource.LANE to "bac",
                PlaySource.ARTIST_MIX to "bac",
                PlaySource.STATS to "bac",
                PlaySource.STYLE_MIX to "bac",
            )

        val actual =
            PlaySource.entries.associateWith {
                val queue =
                    PlayQueue(ReverseShuffle, Random(1), artistShuffle = forArtists, recentlyAdded = forRecentlyAdded)
                queue.replace(refs("cab"), 0, it, shuffled = true, randomStart = true)
                queue.names()
            }

        assertEquals(expected, actual)
    }

    @Test
    fun `only a Discover queue refills as Discover`() {
        val expected: Map<PlaySource, RefillSeed?> =
            mapOf(
                PlaySource.SHUFFLE_ALL to null,
                PlaySource.ARTIST_SHUFFLE to null,
                PlaySource.SEARCH to null,
                PlaySource.ALBUM to null,
                PlaySource.FOLDER to null,
                PlaySource.RECENTLY_ADDED to null,
                PlaySource.MIX to null,
                PlaySource.RADIO to null,
                PlaySource.DISCOVER to RefillSeed.Discover,
                PlaySource.REWIND to null,
                PlaySource.TOP100 to null,
                PlaySource.PLAYLIST to null,
                PlaySource.QUEUE to null,
                PlaySource.SONGS to null,
                PlaySource.ARTIST to null,
                PlaySource.LANE to null,
                PlaySource.ARTIST_MIX to null,
                PlaySource.STATS to null,
                PlaySource.STYLE_MIX to null,
            )

        val actual =
            PlaySource.entries.associateWith {
                val queue = PlayQueue(ReverseShuffle, Random(1))
                queue.replace(refs("ab"), 0, it, shuffled = false)
                queue.refillSignal()?.seed
            }

        assertEquals(expected, actual)
    }
}
