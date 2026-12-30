package dev.tomasflopes.musicplayer.data.repo

import app.cash.turbine.test
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import kotlin.coroutines.ContinuationInterceptor

/** Stands for Room: every collection of [observeSongs] maps the rows again, as `RoomSongReader` does. */
private class MappingReader(
    private val failures: Int = 0,
) : SongReader {
    val rows = MutableStateFlow(listOf(1L, 2L))
    val mappedOn = mutableListOf<CoroutineDispatcher>()
    private var failed = 0

    override fun observeSongs(): Flow<List<Song>> =
        flow {
            if (failed < failures) {
                failed++
                error("query failed")
            }
            rows.collect { emit(it) }
        }.map { ids ->
            mappedOn += currentCoroutineContext()[ContinuationInterceptor] as CoroutineDispatcher
            ids.map(::song)
        }

    override fun observeAddedSince(epochSec: Long): Flow<List<Song>> = error("unused")

    override fun observeAlbumSongs(id: AlbumId): Flow<List<Song>> = error("unused")

    override fun observeArtistSongs(id: ArtistId): Flow<List<Song>> = error("unused")

    override fun observeFeaturedOn(id: ArtistId): Flow<List<Song>> = error("unused")

    override fun observeFolderSongs(folderPath: String): Flow<List<Song>> = error("unused")

    override suspend fun songsByIds(ids: List<SongId>): List<Song> = ids.map { song(it.value) }

    override suspend fun allSongRefs(): List<SongRef> = emptyList()
}

private fun song(id: Long) =
    Song(
        id = SongId(id),
        contentUri = "content://$id",
        volumeName = "external_primary",
        path = "Music/$id.mp3",
        fileName = "$id.mp3",
        folderPath = "Music",
        title = "$id",
        artistId = ArtistId(1),
        artistName = "a",
        albumId = null,
        albumTitle = null,
        albumArtist = null,
        trackNumber = null,
        discNumber = null,
        durationMs = 1_000,
        hasCover = false,
        dateAddedEpochSec = 0,
    )

private fun List<Song>.ids() = map { it.id.value }

@OptIn(ExperimentalCoroutinesApi::class)
class SharedSongReaderTest {
    private val errors = mutableListOf<Throwable>()

    private fun TestScope.shared(
        source: SongReader,
        scope: CoroutineScope = backgroundScope,
    ) = SharedSongReader(source, scope) { errors += it }

    @Test
    fun `two collectors and a later first cause one mapping`() =
        runTest {
            val source = MappingReader()
            val reader = shared(source)
            reader.observeSongs().test {
                val one = awaitItem()
                reader.observeSongs().test { assertSame(one, awaitItem()) }
                assertSame(one, reader.observeSongs().first())
            }
            assertEquals(1, source.mappedOn.size)
        }

    @Test
    fun `a change gives everyone a new list and a gone song disappears`() =
        runTest {
            val source = MappingReader()
            val reader = shared(source)
            reader.observeSongs().test {
                assertEquals(listOf(1L, 2L), awaitItem().ids())
                reader.observeSongs().test {
                    assertEquals(listOf(1L, 2L), awaitItem().ids())
                    source.rows.value = listOf(2L)
                    assertEquals(listOf(2L), awaitItem().ids())
                }
                assertEquals(listOf(2L), awaitItem().ids())
            }
        }

    @Test
    fun `a change while nobody collects is seen by the next first`() =
        runTest {
            val source = MappingReader()
            val reader = shared(source)
            reader.observeSongs().first()
            source.rows.value = listOf(3L)
            runCurrent()
            assertEquals(listOf(3L), reader.observeSongs().first().ids())
        }

    @Test
    fun `the mapping runs in the given scope, not on the caller's dispatcher`() =
        runTest {
            val source = MappingReader()
            val reader = shared(source)
            val caller = StandardTestDispatcher(testScheduler)
            withContext(caller) { reader.observeSongs().first() }
            assertEquals(backgroundScope.coroutineContext[ContinuationInterceptor], source.mappedOn.single())
        }

    @Test
    fun `an error is reported and the flow is read again`() =
        runTest {
            val source = MappingReader(failures = 1)
            val reader = shared(source)
            reader.observeSongs().test {
                advanceUntilIdle()
                testScheduler.advanceTimeBy(SharedSongReader.RETRY_MS + 1)
                assertEquals(listOf(1L, 2L), awaitItem().ids())
                source.rows.value = listOf(1L)
                assertEquals(listOf(1L), awaitItem().ids())
            }
            assertEquals(listOf("query failed"), errors.map { it.message })
        }
}
