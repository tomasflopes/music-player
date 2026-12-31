package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class ExtendSingleSongsSettingsViewModelTest {
    private val settings = FakeSettingsRepository()

    @Test
    fun `starts on`() =
        runTest {
            assertTrue(ExtendSingleSongsSettingsViewModel(settings).enabled.value)
        }

    @Test
    fun `the switch is saved`() =
        runTest {
            val viewModel = ExtendSingleSongsSettingsViewModel(settings)

            viewModel.onEnabled(false)
            assertFalse(settings.extendSingleSongsOn.value)

            viewModel.onEnabled(true)
            assertTrue(settings.extendSingleSongsOn.value)
        }
}
