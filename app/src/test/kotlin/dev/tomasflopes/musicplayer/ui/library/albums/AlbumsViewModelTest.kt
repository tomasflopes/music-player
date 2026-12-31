package dev.tomasflopes.musicplayer.ui.library.albums

import dev.tomasflopes.musicplayer.core.model.Section
import dev.tomasflopes.musicplayer.fakes.FakeAlbumReader
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testAlbum
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.ui.library.IndexedList
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class AlbumsViewModelTest {
    private val cover = testSong(100, albumId = 10, hasCover = true)

    private val damn = testAlbum(10, "DAMN.", "Kendrick Lamar", coverSongId = 100)
    private val darkSide = testAlbum(11, "The Dark Side", "Pink Floyd")
    private val zen = testAlbum(12, "Zen", "Sample")
    private val library = listOf(damn, darkSide, zen)

    private val songs = FakeSongReader(songs = listOf(cover))

    private fun viewModel() = AlbumsViewModel(songs, FakeAlbumReader(library))

    private suspend fun AlbumsViewModel.loaded(): IndexedList<AlbumListItem> = albums.filterNotNull().first()

    @Test
    fun `sections match the sort keys, so The Dark Side is under D`() =
        runTest {
            val shown = viewModel().loaded()

            assertEquals(listOf(Section('D', 0), Section('Z', 2)), shown.sections)
            assertEquals(library, shown.items.map { it.album })
        }

    @Test
    fun `an album's cover is the song its coverSongId names, or none`() =
        runTest {
            val shown = viewModel().loaded()

            assertEquals(cover, shown.items[0].cover)
            assertNull(shown.items[1].cover)
        }
}
