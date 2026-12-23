package dev.tomasflopes.musicplayer.ui.settings.sync

import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.fakes.FakeSyncController
import dev.tomasflopes.musicplayer.fakes.FakeSyncSettingsStore
import dev.tomasflopes.musicplayer.fakes.FakeSyncTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class LibrarySyncViewModelTest {
    private val settings = FakeSyncSettingsStore(SyncSettings(enabled = true))
    private val tokens = FakeSyncTokenStore()
    private val controller = FakeSyncController()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): LibrarySyncViewModel {
        val model = LibrarySyncViewModel(settings, tokens, controller, Clock.systemUTC())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        return model
    }

    private fun LibrarySyncViewModel.ui() = checkNotNull(state.value)

    @Test
    fun `only a good address is saved, normalised`() =
        runTest {
            val model = viewModel()
            assertFalse(model.saveAddress("http://mini"))
            assertNull(model.ui().address)
            assertTrue(model.saveAddress(" mini:8443/ "))
            assertEquals("https://mini:8443", model.ui().address)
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
            model.saveAddress("mini")
            model.setWifiOnly(false)
            model.setEnabled(false)
            assertEquals("Off", model.ui().rowValue)
            model.setEnabled(true)
            assertEquals("https://mini", model.ui().address)
            assertFalse(model.ui().wifiOnly)
        }

    @Test
    fun `cancel reaches the controller`() =
        runTest {
            viewModel().cancel()
            assertEquals(1, controller.cancelled)
        }
}
