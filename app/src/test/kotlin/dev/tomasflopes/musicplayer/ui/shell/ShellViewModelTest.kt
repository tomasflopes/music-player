package dev.tomasflopes.musicplayer.ui.shell

import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.MusicRootResolver
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeScanController
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.ui.components.PlayingSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShellViewModelTest {
    private val settings = FakeSettingsRepository()
    private val scanner = FakeScanController()
    private val playback = FakePlaybackController()
    private val resolver =
        object : MusicRootResolver {
            override fun resolve(
                treeUri: String,
                treeDocumentId: String,
            ): MusicRoot? = if (':' in treeDocumentId) MusicRoot(treeUri, "external_primary", "Music/") else null
        }

    private fun viewModel() = ShellViewModel(settings, resolver, scanner, playback)

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a picked folder is saved and scanned once`() {
        viewModel().folderPicked("content://tree", "primary:Music")

        assertEquals(MusicRoot("content://tree", "external_primary", "Music/"), settings.root.value)
        assertEquals(1, scanner.scanRequests)
    }

    @Test
    fun `picking another folder later replaces the saved one and scans again`() {
        val viewModel = viewModel()
        viewModel.folderPicked("content://first", "primary:Music")

        viewModel.folderPicked("content://second", "1A2B-3C4D:Songs")

        assertEquals(MusicRoot("content://second", "external_primary", "Music/"), settings.root.value)
        assertEquals(2, scanner.scanRequests)
    }

    @Test
    fun `a folder MediaStore does not list changes nothing`() {
        viewModel().folderPicked("content://tree", "downloads")

        assertNull(settings.root.value)
        assertEquals(0, scanner.scanRequests)
    }

    @Test
    fun `the prompt shows until a folder is saved, then the tabs`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(ShellState.NEEDS_FOLDER, viewModel.state.first { it != ShellState.LOADING })

            viewModel.folderPicked("content://tree", "primary:Music")

            assertEquals(ShellState.READY, viewModel.state.first { it == ShellState.READY })
        }

    @Test
    fun `the playing song changes with the song and play or pause, and with nothing else`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            val seen = mutableListOf<PlayingSong?>()
            backgroundScope.launch { viewModel.playingSong.collect { seen += it } }
            val first = testSong(1)
            val second = testSong(2)

            playback.playbackState.value = PlaybackState(current = first, isPlaying = true)
            playback.playbackState.value = PlaybackState(current = first, isPlaying = true, shuffle = true)
            playback.playbackPosition.value = PlaybackPosition(positionMs = 5_000)
            playback.playbackState.value = PlaybackState(current = first)
            playback.playbackState.value = PlaybackState(current = second)
            playback.playbackState.value = PlaybackState()

            assertEquals(
                listOf(
                    null,
                    PlayingSong(first.id, true),
                    PlayingSong(first.id, false),
                    PlayingSong(second.id, false),
                    null,
                ),
                seen,
            )
        }
}
