package dev.tomasflopes.musicplayer.core.model.stats

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import kotlinx.coroutines.runBlocking

/** A library song as the contract seeds it, with explicit ids so every implementation can use the same ones. */
data class ContractSong(
    val songId: Long,
    val artistId: Long,
    val albumId: Long?,
    val artistName: String = "artist $artistId",
)

/** One named check; plain code, so JUnit 5 (`check`) and JUnit 4 (`deviceCheck`, Room) can both run it. */
class AggregatesCheck(
    val name: String,
    val run: () -> Unit,
)

/**
 * Builds a fresh [ListeningAggregates] holding exactly these songs and log rows (rows in logging order), counting
 * plays by [ListeningAggregatesContract.countedPlay].
 */
fun interface AggregatesFactory {
    fun create(
        songs: List<ContractSong>,
        plays: List<PlayEvent>,
    ): ListeningAggregates
}

/**
 * What every [ListeningAggregates] must do (ADR 0088): count in the rankings each row with enough listening, once
 * and whatever its source (ADR 0150), keep every row for the other numbers, rank by plays then by id, treat a range as half-open, count main artists and albums through the song, apply the
 * listened-time rule, find first-ever plays against the whole log, bucket by time, and keep log order.
 */
object ListeningAggregatesContract {
    private const val B = ListeningAggregates.BUCKET_MS
    private val songs =
        listOf(
            ContractSong(1, artistId = 10, albumId = 100),
            ContractSong(2, artistId = 10, albumId = 100),
            ContractSong(3, artistId = 11, albumId = null),
            ContractSong(4, artistId = 12, albumId = 101),
        )
    private val everything = TimeRange(0, 1_000_000_000)

    val countedPlay = CountedPlay(minListenedMs = 30_000, completedFraction = 0.8)

    fun checks(factory: AggregatesFactory): List<AggregatesCheck> =
        listOf(
            AggregatesCheck("every long enough play counts once, whatever its source") { everySourceCounts(factory) },
            AggregatesCheck("a play counts from the minimum listening on, however it ended") { minimum(factory) },
            AggregatesCheck("a shorter song counts when it was completed") { shortSong(factory) },
            AggregatesCheck("a song with only short plays is in no ranking") { onlyShort(factory) },
            AggregatesCheck("short plays do not move a song up") { shortPlaysAndOrder(factory) },
            AggregatesCheck("short plays stay in the time, the clock and the first plays") { shortPlaysKept(factory) },
            AggregatesCheck("songs rank by plays then song id, and the limit keeps the best") { songRanking(factory) },
            AggregatesCheck("a range includes its start and leaves out its end") { halfOpen(factory) },
            AggregatesCheck("artists are the main artist of the song, summed") { artists(factory) },
            AggregatesCheck("albums leave out songs without one") { albums(factory) },
            AggregatesCheck("listened time clamps to the duration and skips impossible rows") { listened(factory) },
            AggregatesCheck("listened time per bucket adds up to the listened time") { listenedBuckets(factory) },
            AggregatesCheck("an artist's songs rank as the songs do") { artistSongs(factory) },
            AggregatesCheck("first plays are checked against the whole log") { firstPlays(factory) },
            AggregatesCheck("artists of new songs rank by songs, then plays, then name") { newArtists(factory) },
            AggregatesCheck("plays are counted per time bucket, oldest first") { buckets(factory) },
            AggregatesCheck("rows in order keep the logging order of equal times") { inOrder(factory) },
            AggregatesCheck("the earliest play is the oldest start, or none") { earliest(factory) },
            AggregatesCheck("an empty log gives empty answers") { emptyLog(factory) },
        )

    private fun play(
        song: Long,
        at: Long,
        listenedMs: Long = 200_000,
        durationMs: Long = 200_000,
        endedBy: EndedBy = EndedBy.COMPLETED,
        source: PlaySource = PlaySource.SHUFFLE_ALL,
    ) = PlayEvent(SongId(song), at, listenedMs, durationMs, endedBy, source, StartedBy.AUTO, shuffle = true)

    private fun expect(
        expected: Any?,
        actual: Any?,
    ) = check(expected == actual) { "expected $expected but was $actual" }

    private fun everySourceCounts(factory: AggregatesFactory) {
        val plays =
            listOf(
                play(1, 10),
                play(1, 20, source = PlaySource.MIX),
                play(1, 30, source = PlaySource.PLAYLIST),
                play(1, 40, listenedMs = 40_000, endedBy = EndedBy.SKIPPED),
                play(2, 50),
            )
        val aggregates = factory.create(songs, plays)
        expect(listOf(SongPlays(SongId(1), 4), SongPlays(SongId(2), 1)), songPlays(aggregates, everything))
    }

    private fun minimum(factory: AggregatesFactory) {
        val plays =
            listOf(
                play(1, 1, listenedMs = 29_999, endedBy = EndedBy.SKIPPED),
                play(2, 2, listenedMs = 30_000, endedBy = EndedBy.SKIPPED),
                play(3, 3, listenedMs = 30_000, endedBy = EndedBy.STOPPED),
                // Logged as completed, but the song is long enough to need the minimum.
                play(4, 4, listenedMs = 29_999),
            )
        val aggregates = factory.create(songs, plays)
        expect(listOf(SongPlays(SongId(2), 1), SongPlays(SongId(3), 1)), songPlays(aggregates, everything))
    }

    private fun shortSong(factory: AggregatesFactory) {
        val plays =
            listOf(
                play(1, 1, listenedMs = 20_000, durationMs = 20_000),
                play(2, 2, listenedMs = 17_000, durationMs = 20_000, endedBy = EndedBy.SKIPPED),
                play(3, 3, listenedMs = 16_000, durationMs = 20_000, endedBy = EndedBy.SKIPPED),
                play(4, 4, listenedMs = 2_000, durationMs = 20_000, endedBy = EndedBy.STOPPED),
            )
        val aggregates = factory.create(songs, plays)
        expect(listOf(SongPlays(SongId(1), 1), SongPlays(SongId(2), 1)), songPlays(aggregates, everything))
    }

    private fun skip(
        song: Long,
        at: Long,
    ) = play(song, at, listenedMs = 3_000, endedBy = EndedBy.SKIPPED)

    private fun onlyShort(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, listOf(skip(4, 1), skip(4, 2), play(1, 3)))
        runBlocking {
            val all = ListeningAggregates.ALL
            expect(listOf(SongPlays(SongId(1), 1)), aggregates.songPlays(everything, all))
            expect(listOf(ArtistPlays(ArtistId(10), 1)), aggregates.artistPlays(everything, all))
            expect(listOf(AlbumPlays(AlbumId(100), 1)), aggregates.albumPlays(everything, all))
        }
    }

    private fun shortPlaysAndOrder(factory: AggregatesFactory) {
        val plays = listOf(play(1, 1), skip(1, 2), skip(1, 3), play(4, 4), play(4, 5))
        val aggregates = factory.create(songs, plays)
        expect(listOf(SongPlays(SongId(4), 2), SongPlays(SongId(1), 1)), songPlays(aggregates, everything))
        expect(
            listOf(ArtistPlays(ArtistId(12), 2), ArtistPlays(ArtistId(10), 1)),
            runBlocking { aggregates.artistPlays(everything, ListeningAggregates.ALL) },
        )
    }

    private fun shortPlaysKept(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, listOf(skip(1, 5), play(2, 10)))
        runBlocking {
            expect(203_000L, aggregates.listenedMs(everything))
            expect(listOf(TimeBucketPlays(0, 2)), aggregates.playsPerBucket(everything))
            expect(2, aggregates.firstPlayCount(everything))
            expect(2, aggregates.playsInOrder(everything).size)
        }
    }

    private fun songRanking(factory: AggregatesFactory) {
        val plays = listOf(play(4, 1), play(3, 2), play(2, 3), play(1, 4), play(1, 5))
        val aggregates = factory.create(songs, plays)
        val expected = listOf(SongPlays(SongId(1), 2), SongPlays(SongId(2), 1), SongPlays(SongId(3), 1))
        expect(expected, runBlocking { aggregates.songPlays(everything, limit = 3) })
    }

    private fun halfOpen(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, listOf(play(1, 99), play(2, 100), play(3, 199), play(4, 200)))
        expect(
            listOf(SongId(2), SongId(3)),
            songPlays(aggregates, TimeRange(100, 200)).map { it.songId },
        )
    }

    private fun artists(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, listOf(play(1, 1), play(2, 2), play(3, 3), play(4, 4), play(4, 5)))
        val expected =
            listOf(ArtistPlays(ArtistId(10), 2), ArtistPlays(ArtistId(12), 2), ArtistPlays(ArtistId(11), 1))
        expect(expected, runBlocking { aggregates.artistPlays(everything, ListeningAggregates.ALL) })
    }

    private fun albums(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, listOf(play(1, 1), play(2, 2), play(3, 3), play(4, 4)))
        val expected = listOf(AlbumPlays(AlbumId(100), 2), AlbumPlays(AlbumId(101), 1))
        expect(expected, runBlocking { aggregates.albumPlays(everything, ListeningAggregates.ALL) })
    }

    private fun listened(factory: AggregatesFactory) {
        val plays =
            listOf(
                play(1, 1, listenedMs = 50_000),
                play(1, 2, listenedMs = 300_000),
                play(1, 3, listenedMs = 100, durationMs = 0),
                play(1, 4, listenedMs = -5),
                play(1, 5, listenedMs = 10_000, durationMs = ListenedTime.MAX_SONG_MS + 1),
            )
        val aggregates = factory.create(songs, plays)
        expect(250_000L, runBlocking { aggregates.listenedMs(everything) })
    }

    private fun listenedBuckets(factory: AggregatesFactory) {
        val plays =
            listOf(
                play(1, 5 * B + 7, listenedMs = 50_000),
                play(2, 2 * B + 5, listenedMs = 300_000),
                play(1, 2 * B + 10, listenedMs = 10_000),
                play(1, 3 * B, listenedMs = 100, durationMs = 0),
                play(1, 4 * B, listenedMs = 10_000, durationMs = ListenedTime.MAX_SONG_MS + 1),
            )
        val aggregates = factory.create(songs, plays)
        val buckets = runBlocking { aggregates.listenedPerBucket(everything) }
        expect(listOf(TimeBucketListened(2 * B, 210_000), TimeBucketListened(5 * B, 50_000)), buckets)
        expect(runBlocking { aggregates.listenedMs(everything) }, buckets.sumOf { it.listenedMs })
        expect(
            listOf(TimeBucketListened(5 * B, 50_000)),
            runBlocking { aggregates.listenedPerBucket(TimeRange(5 * B, 6 * B)) },
        )
    }

    private fun artistSongs(factory: AggregatesFactory) {
        val plays =
            listOf(
                play(2, 1),
                play(1, 2),
                play(1, 3),
                play(2, 4),
                play(2, 5),
                play(4, 6),
                play(1, 7, listenedMs = 1_000, endedBy = EndedBy.SKIPPED),
                play(1, 2_000_000_000),
            )
        val aggregates = factory.create(songs, plays)
        val expected = listOf(SongPlays(SongId(2), 3), SongPlays(SongId(1), 2))
        expect(expected, runBlocking { aggregates.artistSongPlays(everything, ArtistId(10), ListeningAggregates.ALL) })
        expect(expected.take(1), runBlocking { aggregates.artistSongPlays(everything, ArtistId(10), 1) })
        expect(emptyList<SongPlays>(), runBlocking { aggregates.artistSongPlays(everything, ArtistId(99), 5) })
    }

    private fun firstPlays(factory: AggregatesFactory) {
        val aggregates =
            factory.create(
                songs,
                listOf(play(1, 100), play(1, 4_500), play(2, 5_000), play(2, 6_000), play(3, 7_000)),
            )
        val range = TimeRange(4_000, 10_000)
        expect(
            listOf(FirstPlay(SongId(2), 5_000), FirstPlay(SongId(3), 7_000)),
            runBlocking { aggregates.firstPlays(range, ListeningAggregates.ALL) },
        )
        expect(listOf(FirstPlay(SongId(2), 5_000)), runBlocking { aggregates.firstPlays(range, 1) })
        expect(2, runBlocking { aggregates.firstPlayCount(range) })
    }

    private fun newArtists(factory: AggregatesFactory) {
        val library =
            listOf(
                ContractSong(1, artistId = 1, albumId = null, artistName = "zed"),
                ContractSong(2, artistId = 1, albumId = null, artistName = "zed"),
                ContractSong(3, artistId = 2, albumId = null, artistName = "Bia"),
                ContractSong(4, artistId = 2, albumId = null, artistName = "Bia"),
                ContractSong(5, artistId = 3, albumId = null, artistName = "ana"),
                ContractSong(6, artistId = 3, albumId = null, artistName = "ana"),
                ContractSong(7, artistId = 4, albumId = null),
                ContractSong(8, artistId = 4, albumId = null),
                ContractSong(9, artistId = 4, albumId = null),
                ContractSong(10, artistId = 5, albumId = null),
                ContractSong(11, artistId = 5, albumId = null),
            )
        val plays =
            listOf(1L, 2, 3, 4, 5, 6, 7, 8, 9, 10).map { play(it, 5_000 + it) } +
                listOf(play(1, 6_000), play(11, 100), play(11, 6_100), play(11, 6_200))
        val aggregates = factory.create(library, plays)
        val range = TimeRange(4_000, 10_000)
        val expected =
            listOf(
                ArtistNewSongs(ArtistId(4), 3),
                ArtistNewSongs(ArtistId(1), 2),
                ArtistNewSongs(ArtistId(3), 2),
                ArtistNewSongs(ArtistId(2), 2),
            )
        expect(expected, runBlocking { aggregates.firstPlayArtists(range, ListeningAggregates.ALL) })
        expect(expected.take(3), runBlocking { aggregates.firstPlayArtists(range, 3) })
    }

    private fun buckets(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, listOf(play(1, 5 * B + 7), play(1, 2 * B + 5), play(2, 2 * B + 10)))
        expect(
            listOf(TimeBucketPlays(2 * B, 2), TimeBucketPlays(5 * B, 1)),
            runBlocking { aggregates.playsPerBucket(everything) },
        )
    }

    private fun inOrder(factory: AggregatesFactory) {
        val plays = listOf(play(2, 10), play(1, 10), play(3, 5), play(4, 500))
        val aggregates = factory.create(songs, plays)
        expect(
            listOf(SongId(3), SongId(2), SongId(1)),
            runBlocking { aggregates.playsInOrder(TimeRange(0, 100)) }.map { it.songId },
        )
    }

    private fun earliest(factory: AggregatesFactory) {
        expect(null, runBlocking { factory.create(songs, emptyList()).earliestPlayAt() })
        expect(5L, runBlocking { factory.create(songs, listOf(play(1, 9), play(2, 5))).earliestPlayAt() })
    }

    private fun emptyLog(factory: AggregatesFactory) {
        val aggregates = factory.create(songs, emptyList())
        runBlocking {
            expect(emptyList<SongPlays>(), aggregates.songPlays(everything, ListeningAggregates.ALL))
            expect(emptyList<ArtistPlays>(), aggregates.artistPlays(everything, ListeningAggregates.ALL))
            expect(emptyList<AlbumPlays>(), aggregates.albumPlays(everything, ListeningAggregates.ALL))
            expect(0L, aggregates.listenedMs(everything))
            expect(0, aggregates.firstPlayCount(everything))
            expect(emptyList<ArtistNewSongs>(), aggregates.firstPlayArtists(everything, ListeningAggregates.ALL))
            expect(emptyList<TimeBucketPlays>(), aggregates.playsPerBucket(everything))
            expect(emptyList<TimeBucketListened>(), aggregates.listenedPerBucket(everything))
            expect(emptyList<PlayEvent>(), aggregates.playsInOrder(everything))
        }
    }

    private fun songPlays(
        aggregates: ListeningAggregates,
        range: TimeRange,
    ) = runBlocking { aggregates.songPlays(range, ListeningAggregates.ALL) }
}
