package dev.tomasflopes.musicplayer.core.artistimage.albumtrack

import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverRequests
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumMatch
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.FakeDeezer
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.FetchResult
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.NONE_FOUND_TRUSTED_MS
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.NOTHING
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.RequestPacer
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.normalizedMatcher
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.search.TextNormalizer
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val NOW = 100L * 24 * 60 * 60 * 1000
private const val NORMAL = 1L
private const val DELUXE = 2L

private class FakeTrackStore(
    var albums: List<UnnumberedAlbum>,
) : AlbumTrackStore {
    val kept = mutableMapOf<AlbumId, AlbumTracks>()

    override suspend fun unnumberedAlbums() = albums.map { it.copy(lookup = kept[it.id]?.lookup ?: it.lookup) }

    override suspend fun keep(albums: List<AlbumTracks>) = albums.forEach { kept[it.album] = it }

    override suspend fun forgetDeparted() = Unit

    override fun observeProgress() = emptyFlow<AlbumTrackProgress>()

    override fun observeLookup(album: AlbumId) = emptyFlow<TrackLookup?>()
}

private class Track(
    val title: String,
    val number: Int,
    val disc: Int = 1,
    val seconds: Int = 100,
    val short: String = title,
    val id: Long = number.toLong(),
)

private fun tracksJson(
    vararg tracks: Track,
    more: Boolean = false,
) = tracks.joinToString(",", """{"data":[""", if (more) """],"next":"x"}""" else "]}") {
    """{"id":${it.id},"artist":{"name":"The Testers"},""" +
        """"title":"${it.title}","title_short":"${it.short}","duration":${it.seconds},""" +
        """"track_position":${it.number},"disk_number":${it.disc}}"""
}

private fun editionsJson(vararg editions: Pair<Long, String>) =
    editions.joinToString(",", """{"data":[""", "]}") {
        """{"id":${it.first},"title":"${it.second}","artist":{"name":"The Testers"},"cover_xl":"xl"}"""
    }

private fun song(
    id: Long,
    title: String,
    seconds: Int = 100,
) = AlbumSong(SongId(id), title, seconds * 1_000L)

private fun album(vararg songs: AlbumSong) =
    UnnumberedAlbum(AlbumId(1), "Made Up Record", "The Testers", emptyList(), songs.toList(), null)

class AlbumTrackFetcherTest {
    private val store = FakeTrackStore(listOf(album(song(1, "Red Lantern"), song(2, "Blue Harbour"))))
    private val deezer = FakeDeezer().apply { albums = { editionsJson(NORMAL to "Made Up Record") } }
    private var allowed = true
    private var now = NOW

    private val fetcher =
        AlbumTrackFetcher(
            store,
            deezer,
            AlbumMatch(normalizedMatcher, TextNormalizer::variants),
            TrackMatch(normalizedMatcher, TextNormalizer::variants),
            AlbumCoverRequests({ allowed }, RequestPacer(TimeSource { NOW }, maxRequests = 1_000)),
            { now },
        )

    private fun numbers() = store.kept[AlbumId(1)]?.numbers?.associate { it.song.value to (it.disc to it.number) }

    private suspend fun match(
        songs: Array<AlbumSong>,
        vararg tracks: Track,
    ): Map<Long, Pair<Int, Int>>? {
        store.albums = listOf(album(*songs))
        deezer.tracks = { _, _ -> tracksJson(*tracks) }
        fetcher.run()
        return numbers()
    }

    @Test
    fun `the edition that matches most songs is taken`() =
        runTest {
            store.albums = listOf(album(song(1, "Red Lantern"), song(2, "Blue Harbour"), song(3, "Bonus Tide")))
            deezer.albums = { editionsJson(NORMAL to "Made Up Record", DELUXE to "Made Up Record (Deluxe)") }
            deezer.tracks = { id, _ ->
                if (id == NORMAL) {
                    tracksJson(Track("Red Lantern", 1), Track("Blue Harbour", 2))
                } else {
                    tracksJson(Track("Blue Harbour", 1), Track("Red Lantern", 2), Track("Bonus Tide", 3))
                }
            }

            fetcher.run()

            assertEquals(mapOf(1L to (1 to 2), 2L to (1 to 1), 3L to (1 to 3)), numbers())
        }

    @Test
    fun `on a tie the better ranked edition wins`() =
        runTest {
            deezer.albums = { editionsJson(DELUXE to "Made Up Record (Deluxe)", NORMAL to "Made Up Record") }
            deezer.tracks = { id, _ ->
                tracksJson(Track("Red Lantern", if (id == NORMAL) 1 else 7), Track("Blue Harbour", 2))
            }

            fetcher.run()

            assertEquals(1 to 1, numbers()?.get(1))
        }

    @Test
    fun `two discs, brackets, guests, spaces and one typo`() =
        runTest {
            val songs =
                arrayOf(
                    song(1, "Red Lantern (Remastered)"),
                    song(2, "Blue Harbour feat. Somebody"),
                    song(3, "Moon Light"),
                    song(4, "Paper Mountain"),
                )

            val numbers =
                match(
                    songs,
                    Track("Red Lantern", 1),
                    Track("Blue Harbour", 2),
                    Track("Moonlight", 1, disc = 2),
                    Track("Paper Mountian", 2, disc = 2),
                )

            assertEquals(mapOf(1L to (1 to 1), 2L to (1 to 2), 3L to (2 to 1), 4L to (2 to 2)), numbers)
        }

    @Test
    fun `a remix, a live take and a part never stand in for the original`() =
        runTest {
            val songs =
                arrayOf(
                    song(1, "Red Lantern"),
                    song(2, "Red Lantern (Remix)"),
                    song(3, "Blue Harbour (Part 2)"),
                    song(4, "Low Tide (Live)"),
                    song(5, "Green Field"),
                )

            val numbers =
                match(
                    songs,
                    Track("Red Lantern (Remix)", 9, short = "Red Lantern"),
                    Track("Red Lantern", 1),
                    Track("Blue Harbour (Part 1)", 2, short = "Blue Harbour"),
                    Track("Low Tide", 3),
                    Track("Green Field", 4),
                )

            assertEquals(mapOf(1L to (1 to 1), 2L to (1 to 9), 5L to (1 to 4)), numbers)
        }

    @Test
    fun `the same title twice is told apart by length, and length alone never rejects`() =
        runTest {
            val songs = arrayOf(song(1, "Interlude", seconds = 200), song(2, "Interlude", seconds = 40))

            val numbers = match(songs, Track("Interlude", 1, seconds = 45), Track("Interlude", 2, seconds = 900))

            assertEquals(mapOf(1L to (1 to 2), 2L to (1 to 1)), numbers)
        }

    @Test
    fun `a song that is not on the album gets no number`() =
        runTest {
            val songs = arrayOf(song(1, "Red Lantern"), song(2, "Blue Harbour"), song(3, "Elsewhere"))

            val numbers = match(songs, Track("Red Lantern", 1), Track("Blue Harbour", 2))

            assertEquals(setOf(1L, 2L), numbers?.keys)
        }

    @Test
    fun `one match, or less than half, is not found and asked again after thirty days`() =
        runTest {
            val songs = (1L..5).map { song(it, "Song number $it") }.toTypedArray()

            assertEquals(
                emptyMap<Long, Pair<Int, Int>>(),
                match(songs, Track("Song number 1", 1), Track("Song number 2", 2)),
            )
            assertEquals(false, store.kept[AlbumId(1)]?.lookup?.found)

            fetcher.run()
            assertEquals(1, deezer.albumQueries.size)

            now = NOW + NONE_FOUND_TRUSTED_MS
            fetcher.run()
            assertEquals(2, deezer.albumQueries.size)
        }

    @Test
    fun `a changed song makes the album be looked up again`() =
        runTest {
            match(arrayOf(song(1, "Red Lantern"), song(2, "Blue Harbour")), Track("Red Lantern", 1))
            store.albums = listOf(album(song(1, "Red Lantern"), song(2, "Blue Harbour 2")))

            fetcher.run()

            assertEquals(2, deezer.albumQueries.size)
        }

    @Test
    fun `every page of tracks is read`() =
        runTest {
            deezer.tracks = { _, index ->
                if (index == 0) {
                    tracksJson(Track("Red Lantern", 1), more = true)
                } else {
                    tracksJson(Track("Blue Harbour", 2))
                }
            }

            fetcher.run()

            assertEquals(listOf(NORMAL to 0, NORMAL to 1), deezer.trackRequests)
            assertEquals(setOf(1L, 2L), numbers()?.keys)
        }

    @Test
    fun `quota, refusal and failures store nothing`() =
        runTest {
            deezer.tracks = { _, _ -> """{"error":{"code":4}}""" }
            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            deezer.tracks = { _, _ -> null }
            assertEquals(FetchResult.DONE, fetcher.run())

            allowed = false
            deezer.tracks = { _, _ -> NOTHING }
            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            assertEquals(emptyMap<AlbumId, AlbumTracks>(), store.kept)
        }

    @Test
    fun `the word with is part of a title, not the start of a guest`() =
        runTest {
            val songs = arrayOf(song(1, "Stay With Nobody"), song(2, "Blue Harbour"), song(3, "Red Lantern"))

            val found =
                match(songs, Track("Stay With Everyone", 1), Track("Blue Harbour", 2), Track("Red Lantern", 3))

            assertEquals(mapOf(2L to (1 to 2), 3L to (1 to 3)), found)
        }

    @Test
    fun `on a tie the edition with the fewest tracks wins and its other tracks are missing`() =
        runTest {
            deezer.albums = { editionsJson(DELUXE to "Made Up Record (Deluxe)", NORMAL to "Made Up Record") }
            val normal = arrayOf(Track("Red Lantern", 1), Track("Blue Harbour", 2), Track("Green Field", 3))
            deezer.tracks = { id, _ ->
                if (id == NORMAL) tracksJson(*normal) else tracksJson(*normal, Track("Bonus Tide", 4))
            }

            fetcher.run()

            assertEquals(
                listOf(MissingTrack(3, "Green Field", "The Testers", 3, 1, 100)),
                store.kept[AlbumId(1)]?.missing,
            )
        }

    @Test
    fun `a found album whose tracks are not known is asked once more`() {
        val songs = listOf(song(1, "Red Lantern"))
        val old = TrackLookup(true, NOW, trackSignature(songs))

        assertTrue(album(*songs.toTypedArray()).copy(lookup = old).needsSearch(NOW))
        assertFalse(album(*songs.toTypedArray()).copy(lookup = old.copy(tracksKnown = true)).needsSearch(NOW))
    }

    @Test
    fun `a missing song that arrives is matched again and is no longer missing`() =
        runTest {
            val tracks = arrayOf(Track("Red Lantern", 1), Track("Blue Harbour", 2), Track("Green Field", 3))
            match(arrayOf(song(1, "Red Lantern"), song(2, "Blue Harbour")), *tracks)
            store.albums = listOf(album(song(1, "Red Lantern"), song(2, "Blue Harbour"), song(3, "Green Field")))

            fetcher.run()

            assertEquals(emptyList<MissingTrack>(), store.kept[AlbumId(1)]?.missing)
        }
}
