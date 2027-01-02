package dev.tomasflopes.musicplayer.core.artistimage.albumtrack

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.normalizedMatcher
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.search.TextNormalizer
import dev.tomasflopes.musicplayer.core.search.artistKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

private val ALBUM = AlbumId(1)
private val OTHER = AlbumId(2)

private class FakeMissingStore : MissingSongStore {
    var known = emptyList<KnownAlbum>()
    var library = emptyList<LibrarySong>()
    var asked = emptySet<String>()

    override fun observeKnown(album: AlbumId?) = flowOf(known.filter { album == null || it.id == album })

    override suspend fun songsBy(artistKeys: Set<String>): List<LibrarySong> {
        asked = artistKeys
        return library
    }

    override suspend fun setHidden(
        album: AlbumId,
        trackId: Long,
        hidden: Boolean,
    ) = Unit
}

private fun track(
    id: Long,
    title: String,
    artist: String = "The Testers",
    hidden: Boolean = false,
) = MissingTrack(id, title, artist, id.toInt(), 1, 100, hidden)

private fun known(
    mine: Int,
    vararg unmatched: MissingTrack,
): KnownAlbum {
    val songs = (1L..mine).map { AlbumSong(SongId(it), "Mine $it", 1_000) }
    return KnownAlbum(ALBUM, songs, trackSignature(songs), mine, unmatched.toList())
}

class MissingSongsTest {
    private val store = FakeMissingStore()
    private val missing =
        MissingSongs(
            store,
            { setOf(artistKey(it)) - "" },
            TrackMatch(normalizedMatcher, TextNormalizer::variants),
            Dispatchers.Unconfined,
        )

    private suspend fun shown() = missing.observe(ALBUM).first().map { it.title }

    @Test
    fun `a song of the same artist elsewhere in the library is not missing`() =
        runTest {
            store.known = listOf(known(5, track(6, "Red Lantern"), track(7, "Blue Harbour"), track(8, "Low Tide")))
            store.library =
                listOf(
                    LibrarySong(OTHER, "Red Lantern (Remastered)", listOf("the testers")),
                    LibrarySong(null, "Blue Harbour", listOf("Somebody", "The Testers")),
                    LibrarySong(OTHER, "Low Tide (Live)", listOf("The Testers")),
                    LibrarySong(OTHER, "Low Tide", listOf("Somebody Else")),
                )

            assertEquals(listOf("Low Tide"), shown())
            assertEquals(setOf("thetesters"), store.asked)
        }

    @Test
    fun `a song in the same album does not stand in`() =
        runTest {
            store.known = listOf(known(5, track(6, "Red Lantern")))
            store.library = listOf(LibrarySong(ALBUM, "Red Lantern", listOf("The Testers")))

            assertEquals(listOf("Red Lantern"), shown())
        }

    @Test
    fun `a lookup that no longer fits shows nothing`() =
        runTest {
            store.known = listOf(known(5, track(6, "Red Lantern")).copy(signature = "old"))

            assertEquals(emptyList<String>(), shown())
        }

    @Test
    fun `a few single songs are not an album`() =
        runTest {
            val rest = (4L..10).map { track(it, "Other $it") }.toTypedArray()

            store.known = listOf(known(3, *rest))
            assertEquals(emptyList<String>(), shown())

            store.known = listOf(known(4, *rest))
            assertEquals(7, shown().size)

            store.known = listOf(known(3, track(4, "Red Lantern"), track(5, "Blue Harbour")))
            assertEquals(2, shown().size)
        }

    @Test
    fun `counts leave out hidden songs and complete albums`() =
        runTest {
            store.known = listOf(known(5, track(6, "Red Lantern"), track(7, "Blue Harbour", hidden = true)))
            assertEquals(mapOf(ALBUM to 1), missing.observeCounts().first())

            store.known = listOf(known(5, track(7, "Blue Harbour", hidden = true)))
            assertEquals(emptyMap<AlbumId, Int>(), missing.observeCounts().first())
        }
}
