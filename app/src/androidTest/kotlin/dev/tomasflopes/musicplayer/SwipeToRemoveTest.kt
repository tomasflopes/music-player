package dev.tomasflopes.musicplayer

import android.Manifest
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.ui.components.SwipeToRemove
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private const val QUIET_MS = 1_500L

@RunWith(AndroidJUnit4::class)
class SwipeToRemoveTest {
    private val screen = Screen()

    @Test
    fun aRefusedRemovalSlidesTheRowBack() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        val removals = mutableIntStateOf(0)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme {
                        SwipeToRemove(onRemove = { removals.intValue++ }, modifier = Modifier.padding(top = 200.dp)) {
                            Text("Stays", Modifier.fillMaxWidth().padding(24.dp))
                        }
                    }
                }
            }
            val resting = screen.bounds("Stays")
            screen.swipeAway("Stays")
            screen.until("a removal", UI_WAIT_MS) { removals.intValue.takeIf { it > 0 } }
            screen.until("the row back in place", UI_WAIT_MS) {
                screen.find("Stays")?.takeIf { screen.bounds("Stays") == resting }
            }
            Thread.sleep(QUIET_MS)
            val calls = removals.intValue
            Thread.sleep(QUIET_MS)
            assertEquals(calls, removals.intValue)
            assertEquals(resting, screen.bounds("Stays"))
        }
    }
}
