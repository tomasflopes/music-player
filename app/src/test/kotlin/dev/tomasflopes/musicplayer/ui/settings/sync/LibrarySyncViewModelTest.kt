package dev.tomasflopes.musicplayer.ui.settings.sync

import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.sync.InMemoryLibraryWriter
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.FakeSyncController
import dev.tomasflopes.musicplayer.fakes.FakeSyncSettingsStore
import dev.tomasflopes.musicplayer.fakes.FakeSyncTokenStore
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class LibrarySyncViewModelTest {
    private val settings = FakeSyncSettingsStore(SyncSettings(enabled = true))
    private val tokens = FakeSyncTokenStore()
    private val controller = FakeSyncController()
    private val saved = MusicRoot("content://tree/music", "external_primary", "Music/")
    private val library = FakeSettingsRepository().apply { root.value = saved }
    private var access: WriteAccess = WriteAccess.NeedsWriteGrant(saved.treeUri)
    private var held = false
    private val taken = mutableListOf<String>()
    private var tailscale = true
    private val writer =
        object : LibraryWriter by InMemoryLibraryWriter() {
            override suspend fun access() = access
        }

    private val grant =
        WriteGrant { uri ->
            if (held) {
                taken += uri
                access = WriteAccess.Ready
            }
            held
        }

    private fun TestScope.viewModel(): LibrarySyncViewModel {
        val model =
            LibrarySyncViewModel(
                settings,
                tokens,
                controller,
                Clock.systemUTC(),
                writer,
                library,
                grant,
            ) { tailscale }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        return model
    }

    private fun LibrarySyncViewModel.ui() = checkNotNull(state.value)

    @Test
    fun `the Add music page is https only and can be emptied`() =
        runTest {
            val model = viewModel()
            assertFalse(model.saveAddMusicPage("http://localhost"))
            assertTrue(model.saveAddMusicPage("example.com/"))
            assertEquals("https://example.com", model.ui().addMusicPage)
            assertTrue(model.saveAddMusicPage(" "))
            assertNull(model.ui().addMusicPage)
        }

    @Test
    fun `only a good address is saved, normalised`() =
        runTest {
            val model = viewModel()
            assertFalse(model.saveAddress("http://server"))
            assertNull(model.ui().address)
            assertTrue(model.saveAddress(" server:8443/ "))
            assertEquals("https://server:8443", model.ui().address)
        }

    @Test
    fun `only a token of visible ASCII is saved, and the state never holds it`() =
        runTest {
            val model = viewModel()
            listOf("", "   ", "two words", "caf\u00e9", "a\tb").forEach { assertFalse(model.saveToken(it), it) }
            assertNull(tokens.saved)
            assertTrue(model.saveToken("  made-up-token-1\n"))
            assertEquals("made-up-token-1", tokens.saved)
            assertTrue(model.ui().hasToken)
            assertFalse("made-up-token-1" in model.ui().toString())
            model.clearToken()
            assertFalse(model.ui().hasToken)
        }

    @Test
    fun `a blocked message stays until a setting changes or a run starts`() =
        runTest {
            val model = viewModel()
            controller.result = StartResult.Blocked(SyncReport(ReportKind.NEEDS_WIFI))
            val text = "Sync is set to Wi-Fi only. Connect to Wi-Fi and try again."
            model.syncNow()
            assertEquals(text, model.ui().blocked)
            model.setWifiOnly(false)
            assertNull(model.ui().blocked)
            model.syncNow()
            controller.status.value = SyncStatus(running = true)
            assertNull(model.ui().blocked)
            controller.status.value = SyncStatus()
            assertNull(model.ui().blocked)
        }

    @Test
    fun `switching off and on keeps the saved values`() =
        runTest {
            val model = viewModel()
            model.saveAddress("server")
            model.setWifiOnly(false)
            model.setEnabled(false)
            assertEquals("Off", model.ui().rowValue)
            model.setEnabled(true)
            assertEquals("https://server", model.ui().address)
            assertFalse(model.ui().wifiOnly)
        }

    @Test
    fun `a grant Android still holds needs no picker`() =
        runTest {
            val model = viewModel()
            model.checkAccess()
            assertTrue(model.ui().needsWriteGrant)
            held = true
            model.allowWrite { error("no picker") }
            assertFalse(model.ui().needsWriteGrant)
            assertEquals("Write access allowed. Tap Sync now.", model.ui().notice)
        }

    @Test
    fun `the picker opens at the saved folder and takes only that one`() =
        runTest {
            val model = viewModel()
            model.checkAccess()
            var opened: String? = null
            model.allowWrite { opened = it }
            assertEquals(saved.treeUri, opened)
            held = true
            model.folderPicked(null)
            assertNull(model.ui().notice)
            model.folderPicked("content://tree/other")
            assertEquals("That is a different folder. Choose Internal storage/Music.", model.ui().notice)
            assertTrue(taken.isEmpty())
            assertTrue(model.ui().needsWriteGrant)
            model.folderPicked(saved.treeUri)
            assertEquals(listOf(saved.treeUri), taken)
            assertFalse(model.ui().needsWriteGrant)
            assertEquals("Write access allowed. Tap Sync now.", model.ui().notice)
            assertEquals(saved, library.root.value)
        }

    @Test
    fun `access is checked again after a run`() =
        runTest {
            val model = viewModel()
            model.checkAccess()
            access = WriteAccess.Ready
            controller.status.value = SyncStatus(last = LastRun(1, SyncReport(ReportKind.COMPLETED)))
            assertFalse(model.ui().needsWriteGrant)
        }

    @Test
    fun `the answer carries the key that was shown`() =
        runTest {
            val model = viewModel()
            model.answer(QuestionUi("t", "x", "b", "shown", allowsShrink = false))
            model.answer(QuestionUi("t", "x", "b", "shrunk", allowsShrink = true))
            assertEquals(listOf("shown"), controller.confirmed)
            assertEquals(listOf("shrunk"), controller.shrinkAllowed)
        }

    @Test
    fun `a missing Tailscale is said`() =
        runTest {
            val model = viewModel()
            model.openTailscale()
            assertNull(model.ui().notice)
            tailscale = false
            model.openTailscale()
            assertEquals("Tailscale isn't installed on this phone.", model.ui().notice)
        }

    @Test
    fun `cancel reaches the controller`() =
        runTest {
            viewModel().cancel()
            assertEquals(1, controller.cancelled)
        }
}
