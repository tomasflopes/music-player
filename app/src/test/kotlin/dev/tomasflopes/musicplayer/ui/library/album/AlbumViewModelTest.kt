package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumSong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.KnownAlbum
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.trackSignature
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.AlbumOrder
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.model.undo.SingleUndoSlot
import dev.tomasflopes.musicplayer.fakes.FakeAlbumCovers
import dev.tomasflopes.musicplayer.fakes.FakeAlbumReader
import dev.tomasflopes.musicplayer.fakes.FakeAlbumTracks
import dev.tomasflopes.musicplayer.fakes.FakeMissingSongStore
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.FakeSyncSettingsStore
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.fakeMissingSongs
import dev.tomasflopes.musicplayer.fakes.testAlbum
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlayRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class AlbumViewModelTest {
    private val album = testAlbum(10, "Two Discs", "Sample", coverSongId = 21)

    private val discOneTrackOne = testSong(21, albumId = 10, trackNumber = 1, discNumber = 1, hasCover = true)
    private val discOneTrackTwo = testSong(22, albumId = 10, trackNumber = 2, discNumber = 1)
    private val discTwoTrackOne = testSong(23, albumId = 10, trackNumber = 1, discNumber = 2)
    private val twoDiscs =
        listOf(discTwoTrackOne, discOneTrackTwo, discOneTrackOne).sortedWith(AlbumOrder)

    private val noDiscTags =
        listOf(testSong(31, albumId = 11, trackNumber = 1), testSong(32, albumId = 11, trackNumber = 2))
    private val mixedDisc1 =
        listOf(testSong(41, albumId = 12, trackNumber = 1, discNumber = 1), testSong(42, albumId = 12, trackNumber = 2))

    private val unmatched = testSong(53, albumId = 13).copy(afterNumbered = true)
    private val fetched =
        listOf(
            testSong(51, albumId = 13, trackNumber = 1, discNumber = 1),
            testSong(52, albumId = 13, trackNumber = 1, discNumber = 2),
            unmatched,
        )

    private val unnumbered = listOf(testSong(61, albumId = 14), testSong(62, albumId = 14))

    private val playback = FakePlaybackController()
    private val songs =
        FakeSongReader(
            albumSongs =
                mapOf(
                    AlbumId(10) to twoDiscs,
                    AlbumId(11) to noDiscTags,
                    AlbumId(12) to mixedDisc1,
                    AlbumId(13) to fetched,
                    AlbumId(14) to unnumbered,
                ),
        )
    private val albums =
        FakeAlbumReader(
            listOf(
                album,
                testAlbum(11, "No Disc Tags", "Sample"),
                testAlbum(12, "Disc 1 Only", "Sample"),
                testAlbum(13, "Fetched", "Sample"),
                testAlbum(14, "Unnumbered", "Sample"),
            ),
        )

    private val tracks = FakeAlbumTracks()
    private val covers = FakeAlbumCovers()

    private val missingStore = FakeMissingSongStore()
    private val syncSettings = FakeSyncSettingsStore()
    private val undo = SingleUndoSlot()

    private fun TestScope.open(id: Long = 10): AlbumViewModel {
        val viewModel =
            AlbumViewModel(
                playback,
                songs,
                albums,
                tracks,
                covers,
                fakeMissingSongs(missingStore),
                syncSettings,
                undo,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        viewModel.open(AlbumId(id))
        return viewModel
    }

    private fun AlbumViewModel.ready() = assertInstanceOf(AlbumUiState.Ready::class.java, state.value)

    @Test
    fun `shows the album, its cover song and the tracks in album order`() =
        runTest {
            val ready = open().ready()

            assertEquals(album, ready.album)
            assertEquals(discOneTrackOne, ready.cover)
            assertEquals(listOf(discOneTrackOne, discOneTrackTwo, discTwoTrackOne), ready.songs)
        }

    @Test
    fun `the cover can be changed only when no file of the album has one`() =
        runTest {
            assertFalse(open().ready().canChangeCover)
            assertTrue(open(id = 11).ready().canChangeCover)
            val kept = testSong(31, albumId = 11, hasCover = true).copy(keptCover = "album_covers/a")
            assertTrue(open(id = 11).ready().copy(songs = listOf(kept)).canChangeCover)
        }

    @Test
    fun `an album with no cover song shows no cover`() =
        runTest {
            assertNull(open(id = 11).ready().cover)
        }

    @Test
    fun `Play sends the ids in album order, never shuffled`() =
        runTest {
            val viewModel = open()

            viewModel.onPlay()

            val refs = twoDiscs.map { it.ref }
            assertEquals(
                listOf(PlayRequest(refs, 0, shuffle = false, PlaySource.ALBUM, picked = false)),
                playback.requests,
            )
        }

    @Test
    fun `Shuffle sends the same songs with shuffle on, as an album`() =
        runTest {
            val viewModel = open()

            viewModel.onShuffle()

            assertEquals(
                listOf(PlayRequest(twoDiscs.map { it.ref }, 0, shuffle = true, PlaySource.ALBUM, picked = false)),
                playback.requests,
            )
        }

    @Test
    fun `tapping a track plays the album in order from it, as picked`() =
        runTest {
            val viewModel = open()

            viewModel.onTrackClick(2)

            assertEquals(
                listOf(PlayRequest(twoDiscs.map { it.ref }, 2, shuffle = false, PlaySource.ALBUM, picked = true)),
                playback.requests,
            )
        }

    @Test
    fun `a track index outside the album plays nothing`() =
        runTest {
            val viewModel = open()

            viewModel.onTrackClick(3)
            viewModel.onTrackClick(-1)

            assertTrue(playback.requests.isEmpty())
        }

    @Test
    fun `an album with two discs has a header before each disc`() =
        runTest {
            val entries = open().ready().entries

            assertEquals(
                listOf(
                    AlbumEntry.DiscHeader(1),
                    AlbumEntry.Track(0, discOneTrackOne),
                    AlbumEntry.Track(1, discOneTrackTwo),
                    AlbumEntry.DiscHeader(2),
                    AlbumEntry.Track(2, discTwoTrackOne),
                ),
                entries,
            )
        }

    @Test
    fun `a song without a fetched number is queued last and starts no disc of its own`() =
        runTest {
            val viewModel = open(id = 13)

            viewModel.onPlay()

            assertEquals(fetched.map { it.ref }, playback.requests.single().songs)
            assertEquals(
                listOf(1, 2),
                viewModel
                    .ready()
                    .entries
                    .filterIsInstance<AlbumEntry.DiscHeader>()
                    .map { it.disc },
            )
        }

    @Test
    fun `an album without disc tags has no disc headers`() =
        runTest {
            val entries = open(id = 11).ready().entries

            assertEquals(noDiscTags.mapIndexed { index, song -> AlbumEntry.Track(index, song) }, entries)
        }

    @Test
    fun `a missing disc tag counts as disc 1, so one tagged disc 1 shows no headers`() =
        runTest {
            val entries = open(id = 12).ready().entries

            assertTrue(entries.none { it is AlbumEntry.DiscHeader })
        }

    @Test
    fun `the order notice follows the lookup and the setting while the page is open`() =
        runTest {
            val viewModel = open(id = 14)
            assertEquals(AlbumOrderNotice.NotChecked, viewModel.ready().order)

            val signature = trackSignature(unnumbered.map { AlbumSong(it.id, it.title, it.durationMs) })
            tracks.lookups.value = mapOf(AlbumId(14) to TrackLookup(false, 0, signature))
            assertEquals(AlbumOrderNotice.NotFound, viewModel.ready().order)

            tracks.lookups.value = emptyMap()
            covers.mode.value = OnlineMode.OFF
            assertEquals(AlbumOrderNotice.ByFileName, viewModel.ready().order)
        }

    @Test
    fun `an album that does not exist shows not found`() =
        runTest {
            val viewModel = open(id = 99)

            assertEquals(AlbumUiState.NotFound, viewModel.state.value)
        }

    @Test
    fun `Play next and Add to queue send that one song`() =
        runTest {
            val viewModel = open()

            viewModel.onPlayNext(discOneTrackTwo)
            viewModel.onAddToQueue(discTwoTrackOne)

            assertEquals(listOf(listOf(discOneTrackTwo.ref)), playback.playNextCalls)
            assertEquals(listOf(listOf(discTwoTrackOne.ref)), playback.addToQueueCalls)
        }

    @Test
    fun `missing songs are listed apart, open the add page and can be hidden and brought back`() =
        runTest {
            val mine = unnumbered.map { AlbumSong(it.id, it.title, it.durationMs) }
            val track = MissingTrack(9, "Green Field", "", 3, 1, 100)
            missingStore.known.value =
                listOf(KnownAlbum(AlbumId(14), mine, trackSignature(mine), 2, listOf(track)))
            val viewModel = open(id = 14)

            assertEquals(listOf(track), viewModel.ready().missing)
            assertEquals(unnumbered, viewModel.ready().songs)
            assertNull(viewModel.addLink(track))
            syncSettings.setAddMusicPage("https://add.example")
            val link = checkNotNull(viewModel.addLink(track))
            assertTrue(link.startsWith("https://add.example/?add=Sample%20-%20Green%20Field&artist=Sample&"), link)
            assertTrue("&album=" in link, link)

            viewModel.onHideMissing(track)
            assertEquals(listOf(true), viewModel.ready().missing.map { it.hidden })

            undo.undo(checkNotNull(undo.pending.value).id)
            assertEquals(listOf(false), viewModel.ready().missing.map { it.hidden })
        }
}
