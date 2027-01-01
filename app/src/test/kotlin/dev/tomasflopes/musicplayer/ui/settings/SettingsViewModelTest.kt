package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackProgress
import dev.tomasflopes.musicplayer.core.model.config.LibraryConfig
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.ScanPhase
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.fakes.FakeAlbumCovers
import dev.tomasflopes.musicplayer.fakes.FakeAlbumTracks
import dev.tomasflopes.musicplayer.fakes.FakeArtistPhotoSettings
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeScanController
import dev.tomasflopes.musicplayer.fakes.FakeSettingsEntry
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DaysError
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListUiState
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class SettingsViewModelTest {
    private val config = LibraryConfig()
    private val settings = FakeSettingsRepository()
    private val artistPhotos = FakeArtistPhotoSettings()
    private val scanner = FakeScanController()
    private val covers = FakeAlbumCovers()
    private val tracks = FakeAlbumTracks()

    private fun viewModel(vararg entries: FakeSettingsEntry) =
        SettingsViewModel(settings, artistPhotos, config, scanner, entries.toSet(), covers, covers, covers, tracks)

    private fun TestScope.subscribed(viewModel: SettingsViewModel): SettingsViewModel {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        return viewModel
    }

    @Test
    fun `no folder is shown until one is saved, then its path`() =
        runTest {
            val viewModel = subscribed(viewModel())
            assertNull(viewModel.state.value.musicFolder)

            settings.root.value = MusicRoot("content://tree", "external_primary", "Music/")

            assertEquals("Internal storage/Music", viewModel.state.value.musicFolder)
        }

    @Test
    fun `the folder shown follows a change of the saved root`() =
        runTest {
            settings.root.value = MusicRoot("content://old", "external_primary", "Music/")
            val viewModel = subscribed(viewModel())

            settings.setMusicRoot(MusicRoot("content://new", "external_primary", "Music/HipHop/"))

            assertEquals("Internal storage/Music/HipHop", viewModel.state.value.musicFolder)
        }

    @Test
    fun `the window shows the saved days and the quick options`() =
        runTest {
            settings.days.value = 15
            val window = subscribed(viewModel()).state.value.recentlyAdded

            assertEquals(15, window.days)
            assertEquals(config.recentlyAddedQuickOptions, window.quickOptions)
            assertEquals(config.recentlyAddedDaysRange, window.range)
            assertNull(window.error)
        }

    @Test
    fun `choosing a quick option saves it`() =
        runTest {
            val viewModel = subscribed(viewModel())

            assertTrue(viewModel.onQuickDays(60))

            assertEquals(listOf(60), settings.savedDays)
            assertEquals(60, viewModel.state.value.recentlyAdded.days)
        }

    @Test
    fun `a custom value inside the range is saved`() =
        runTest {
            val viewModel = subscribed(viewModel())

            assertTrue(viewModel.onCustomDays(" 45 "))

            assertEquals(listOf(45), settings.savedDays)
            assertNull(viewModel.state.value.recentlyAdded.error)
        }

    @Test
    fun `custom 0 and 5000 are rejected, nothing is saved and the error shows`() =
        runTest {
            val viewModel = subscribed(viewModel())

            assertFalse(viewModel.onCustomDays("0"))
            assertEquals(DaysError.OUT_OF_RANGE, viewModel.state.value.recentlyAdded.error)
            assertFalse(viewModel.onCustomDays("5000"))
            assertEquals(DaysError.OUT_OF_RANGE, viewModel.state.value.recentlyAdded.error)

            assertTrue(settings.savedDays.isEmpty())
            assertEquals(20, viewModel.state.value.recentlyAdded.days)
        }

    @Test
    fun `text that is not a number is rejected and the error clears when the picker closes`() =
        runTest {
            val viewModel = subscribed(viewModel())

            assertFalse(viewModel.onCustomDays("abc"))
            assertEquals(DaysError.NOT_A_NUMBER, viewModel.state.value.recentlyAdded.error)
            viewModel.onPickerDismissed()

            assertNull(viewModel.state.value.recentlyAdded.error)
            assertTrue(settings.savedDays.isEmpty())
        }

    @Test
    fun `the days edited in Settings are the days the Recently added list shows`() =
        runTest {
            val settingsScreen = subscribed(viewModel())
            val listScreen =
                DynamicListViewModel(
                    FakePlaybackController(),
                    setOf<DynamicListProvider>(RecentlyAddedProvider(FakeSongReader(), settings, Clock.systemUTC())),
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { listScreen.state.collect {} }
            listScreen.open(RecentlyAddedProvider.ID)

            settingsScreen.onQuickDays(30)

            assertEquals(30, (listScreen.state.value as DynamicListUiState.Ready).windowDays)
            assertEquals(listOf(30), settings.savedDays)
        }

    @Test
    fun `entries are listed by order then id, so a new one needs no Settings code`() {
        val viewModel =
            viewModel(
                FakeSettingsEntry("b", order = 2),
                FakeSettingsEntry("c", order = 1),
                FakeSettingsEntry("a", order = 2),
            )

        assertEquals(listOf("c", "a", "b"), viewModel.entries.map { it.id })
    }

    @Test
    fun `artist photos default to Wi-Fi only and follow the saved choice`() =
        runTest {
            val viewModel = subscribed(viewModel())
            assertEquals(OnlineMode.WIFI_ONLY, viewModel.state.value.artistPhotos)

            viewModel.onArtistPhotoMode(OnlineMode.OFF)

            assertEquals(OnlineMode.OFF, artistPhotos.current.value)
            assertEquals(OnlineMode.OFF, viewModel.state.value.artistPhotos)
        }

    @Test
    fun `rescan asks the scan controller once`() {
        viewModel().onRescan()

        assertEquals(1, scanner.scanRequests)
    }

    @Test
    fun `the scan's progress is shown for the rescan row`() {
        val viewModel = viewModel()
        assertEquals(ScanPhase.IDLE, viewModel.scan.value.phase)

        scanner.state.value = ScanProgress(ScanPhase.INDEXING, 5, 20)

        assertEquals(ScanProgress(ScanPhase.INDEXING, 5, 20), viewModel.scan.value)
    }

    @Test
    fun `the album cover row shows the choice and how many covers were found or are looked for`() =
        runTest {
            val viewModel = subscribed(viewModel())
            runCurrent()
            assertEquals(null, viewModel.state.value.albumCoverStatus)

            covers.progress.value = AlbumCoverProgress(total = 727, checked = 120, found = 412)
            runCurrent()
            assertEquals("412 of 727 covers", viewModel.state.value.albumCoverStatus)

            tracks.progress.value = AlbumTrackProgress(total = 773, found = 590)
            runCurrent()
            assertEquals("412 of 727 covers, 590 of 773 albums in order", viewModel.state.value.albumCoverStatus)

            covers.running.value = true
            viewModel.onAlbumCoverMode(OnlineMode.ALWAYS)
            runCurrent()
            val status = viewModel.state.value.albumCoverStatus
            assertEquals("Looking up, 412 of 727 covers, 590 of 773 albums in order", status)
            assertEquals(OnlineMode.ALWAYS, viewModel.state.value.albumCovers)
        }

    @Test
    fun `two entries with the same id are refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            SettingsViewModel(
                settings,
                artistPhotos,
                config,
                scanner,
                setOf(FakeSettingsEntry("debug"), FakeSettingsEntry("debug", order = 1)),
                covers,
                covers,
                covers,
                tracks,
            )
        }
    }
}
