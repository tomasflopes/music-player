package dev.tomasflopes.musicplayer

import android.Manifest
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistNameDialog
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RenameCursorTest {
    private val screen = Screen()

    @Test
    fun renameOpensWithTheCursorAfterTheName() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme { PlaylistNameDialog("Rename playlist", "Rename", {}, {}, "Road trip") }
                }
            }
            screen.until("the cursor after the name", UI_WAIT_MS) {
                screen.find("Road trip")?.takeIf { it.textSelectionStart == "Road trip".length }
            }
        }
    }
}
