package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.search.TextNormalizer
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val NOW = 100L * 24 * 60 * 60 * 1000
private const val FOUND = """{"data":[{"title":"Greatest Hits","artist":{"name":"Queen"},"cover_xl":"xl"}]}"""

class AlbumCoverFetcherTest {
    private val store = FakeCoverStore(listOf(coverless(1)))
    private val files = FakeCoverFiles()
    private val deezer = FakeDeezer()
    private val queries = deezer.albumQueries
    private var answer: String? = FOUND
    private var picture: ByteArray? = byteArrayOf(1)
    private var allowed = true
    private var onSearch = {}

    private val fetcher =
        AlbumCoverFetcher(
            store,
            files,
            deezer.apply {
                albums = {
                    onSearch()
                    answer
                }
            },
            { picture },
            AlbumMatch(normalizedMatcher, TextNormalizer::variants),
            AlbumCoverRequests({ allowed }, RequestPacer(TimeSource { NOW }, maxRequests = 1_000)),
            { NOW },
        )

    private fun stored(id: Long = 1) = store.covers[AlbumId(id)]

    private suspend fun many(count: Int) {
        store.albums = (1L..count).map { coverless(it, title = "Album $it") }
    }

    @Test
    fun `a match is downloaded and kept as fetched`() =
        runTest {
            assertEquals(FetchResult.DONE, fetcher.run())

            assertEquals(AlbumCover(AlbumCoverKind.FETCHED, "file0", NOW), stored())
            assertEquals(listOf("Queen Greatest Hits"), queries)
        }

    @Test
    fun `no match is remembered for thirty days`() =
        runTest {
            answer = NOTHING
            fetcher.run()
            assertEquals(AlbumCoverKind.NONE_FOUND, stored()?.kind)

            fetcher.run()
            assertEquals(1, queries.size)

            store.covers[AlbumId(1)] = AlbumCover(AlbumCoverKind.NONE_FOUND, null, NOW - NONE_FOUND_TRUSTED_MS)
            fetcher.run()
            assertEquals(2, queries.size)
        }

    @Test
    fun `chosen and hidden covers are never looked up`() =
        runTest {
            listOf(AlbumCoverKind.CHOSEN, AlbumCoverKind.HIDDEN).forEach {
                store.covers[AlbumId(1)] = AlbumCover(it, null, 0)
                fetcher.run()
            }

            assertEquals(emptyList<String>(), queries)
        }

    @Test
    fun `a fetched cover whose file is missing is fetched again`() =
        runTest {
            store.covers[AlbumId(1)] = AlbumCover(AlbumCoverKind.FETCHED, "gone", 0)

            fetcher.run()

            assertEquals("file0", stored()?.fileName)
        }

    @Test
    fun `a choice made during the search is kept and the download is dropped`() =
        runTest {
            onSearch = { store.covers[AlbumId(1)] = AlbumCover(AlbumCoverKind.HIDDEN, null, 0) }

            fetcher.run()

            assertEquals(AlbumCoverKind.HIDDEN, stored()?.kind)
            assertTrue(files.files.isEmpty())
        }

    @Test
    fun `a failed search, a failed download and a bad picture store nothing`() =
        runTest {
            answer = null
            fetcher.run()
            answer = FOUND
            picture = null
            fetcher.run()
            picture = byteArrayOf(1)
            files.broken = true
            fetcher.run()

            assertNull(stored())
        }

    @Test
    fun `a refusal by quota stops the run and asks for another`() =
        runTest {
            many(10)
            answer = """{"error":{"code":4}}"""

            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            assertTrue(queries.size <= 2)
            assertTrue(store.covers.isEmpty())
        }

    @Test
    fun `several failures in a row stop the run`() =
        runTest {
            many(10)
            answer = null

            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            assertTrue(queries.size < 10)
        }

    @Test
    fun `albums are looked up in the order the store gives them`() =
        runTest {
            many(5)
            answer = NOTHING

            fetcher.run()

            assertEquals((1..5).map { "Queen Album $it" }, queries)
        }

    @Test
    fun `losing the permission to ask during a run stops the requests and asks for another run`() =
        runTest {
            many(5)
            answer = NOTHING
            onSearch = { allowed = false }

            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            assertEquals(1, queries.size)
        }

    private suspend fun onlyInTheList(
        vararg titles: String,
        artist: String = "Queen",
    ) {
        answer = NOTHING
        store.albums = titles.mapIndexed { i, title -> coverless(i + 1L, title) }
        deezer.artists = { artistsJson(7L to artist) }
        deezer.listed = { listJson("Greatest Hits", "Jazz") }
    }

    @Test
    fun `an album the search misses is taken from the artist's list`() =
        runTest {
            onlyInTheList("GreatestHits")

            fetcher.run()

            assertEquals(AlbumCoverKind.FETCHED, stored()?.kind)
            assertEquals(listOf("Queen"), deezer.artistQueries)
            assertEquals(listOf(7L), deezer.lists)
        }

    @Test
    fun `the artist's list is asked once for two albums`() =
        runTest {
            onlyInTheList("Greatest Hits", "Jazz")

            fetcher.run()

            assertEquals(1, deezer.artistQueries.size)
            assertEquals(listOf(7L), deezer.lists)
            assertEquals(listOf(AlbumCoverKind.FETCHED, AlbumCoverKind.FETCHED), store.covers.values.map { it.kind })
        }

    @Test
    fun `up to three artists of the name are asked, and otherwise only the first hit`() =
        runTest {
            onlyInTheList("Innuendo")
            deezer.artists = { artistsJson(1L to "Other", 2L to "Queen", 3L to "queen", 4L to "QUEEN", 5L to "Queen") }
            fetcher.run()
            assertEquals(listOf(2L, 3L, 4L), deezer.lists)

            deezer.lists.clear()
            store.covers.clear()
            deezer.artists = { artistsJson(8L to "Other", 9L to "Another") }
            fetcher.run()
            assertEquals(listOf(8L), deezer.lists)
            assertEquals(AlbumCoverKind.NONE_FOUND, stored()?.kind)
        }

    @Test
    fun `a renamed artist gives a cover for an exact title only`() =
        runTest {
            onlyInTheList("Greatest Hits", "GreatestHits", artist = "Qn")

            fetcher.run()

            assertEquals(AlbumCoverKind.FETCHED, stored(1)?.kind)
            assertEquals(AlbumCoverKind.NONE_FOUND, stored(2)?.kind)
        }

    @Test
    fun `a failure or a refusal in the second step stores nothing`() =
        runTest {
            onlyInTheList("Greatest Hits")
            deezer.artists = { null }
            fetcher.run()
            deezer.artists = { """{"error":{"code":4}}""" }
            assertEquals(FetchResult.RETRY_LATER, fetcher.run())
            deezer.artists = { artistsJson(7L to "Queen") }
            deezer.listed = { null }
            fetcher.run()
            deezer.listed = { """{"error":{"code":4}}""" }
            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            assertTrue(store.covers.isEmpty())
        }

    @Test
    fun `switched off between the steps asks nothing more and stores nothing`() =
        runTest {
            onlyInTheList("Greatest Hits")
            onSearch = { allowed = false }

            assertEquals(FetchResult.RETRY_LATER, fetcher.run())

            assertTrue(deezer.artistQueries.isEmpty())
            assertTrue(store.covers.isEmpty())
        }

    @Test
    fun `files nobody points to are removed`() =
        runTest {
            files.save(byteArrayOf(1), AlbumCoverKind.CHOSEN)
            answer = NOTHING

            fetcher.run()

            assertTrue(files.files.isEmpty())
        }
}
