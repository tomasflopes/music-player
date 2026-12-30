package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.config.MixSeedConfig
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class QueueMixSeedsTest {
    private val now = 100 * DAY
    private val rows = mutableListOf<PlayEvent>()
    private val source =
        object : PlayEventSource {
            override fun observeSince(sinceEpochMs: Long) = flowOf(rows.filter { it.startedAtEpochMs >= sinceEpochMs })
        }
    private val seeds =
        QueueMixSeeds(
            source,
            Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC),
            MixSeedConfig(listenWindowMs = DAY),
        )

    private fun song(
        id: Long,
        title: String = "Song $id",
    ) = Song(
        id = SongId(id),
        title = title,
        artistId = ArtistId(1),
        artistName = "Artist",
        albumId = null,
        albumTitle = null,
        albumArtist = null,
        trackNumber = null,
        discNumber = null,
        durationMs = 200_000,
        volumeName = "external_primary",
        path = "Music/$id.mp3",
        fileName = "$id.mp3",
        folderPath = "Music",
        dateAddedEpochSec = 0,
        contentUri = "content://$id",
        hasCover = false,
    )

    /** Rows ten minutes apart, so they never look like a browsing burst. */
    private fun played(
        id: Long,
        listenedMs: Long = 60_000,
        endedBy: EndedBy = EndedBy.COMPLETED,
        ago: Long = 3_600_000L - rows.size * 600_000L,
    ) {
        rows += PlayEvent(SongId(id), now - ago, listenedMs, 200_000, endedBy, PlaySource.ALBUM, StartedBy.AUTO, false)
    }

    private suspend fun choose(
        queueSeed: Song?,
        current: Song,
        played: List<Song> = emptyList(),
    ) = seeds(queueSeed, current, played).map { it.id.value }

    @Test
    fun `the queue's seed comes first, then the current song, then the listened songs, latest first`() =
        runTest {
            played(1)
            played(2)

            assertEquals(listOf(9L, 3L, 2L, 1L), choose(song(9), song(3), listOf(song(1), song(2))))
        }

    @Test
    fun `a played song that was skipped early, however often, or never logged is left out`() =
        runTest {
            played(1, listenedMs = 2_000, endedBy = EndedBy.SKIPPED)
            played(1, listenedMs = 3_000, endedBy = EndedBy.SKIPPED)
            played(2)

            assertEquals(listOf(5L, 2L), choose(null, song(5), listOf(song(1), song(2), song(3))))
        }

    @Test
    fun `a listen older than the window does not count`() =
        runTest {
            played(1, ago = 2 * DAY)

            assertEquals(listOf(5L), choose(null, song(5), listOf(song(1))))
        }

    @Test
    fun `copies of a song are one seed`() =
        runTest {
            played(1)
            played(2)

            val result = choose(song(9, "Same"), song(3, "same!"), listOf(song(1, "SAME"), song(2)))

            assertEquals(listOf(9L, 2L), result)
        }

    @Test
    fun `the current song as the queue's seed is there once`() =
        runTest {
            assertEquals(listOf(3L), choose(song(3), song(3)))
        }

    @Test
    fun `at most five seeds`() =
        runTest {
            (1L..8L).forEach { played(it) }

            assertEquals(listOf(9L, 8L, 7L, 6L, 5L), choose(null, song(9), (1L..8L).map { song(it) }))
        }

    private companion object {
        const val DAY = 86_400_000L
    }
}
