package dev.tomasflopes.musicplayer

import android.Manifest
import android.graphics.Rect
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
    private val removals = mutableIntStateOf(0)
    private val rows = mutableStateOf(listOf("Goes", "Stays"))

    @Test
    fun aRefusedRemovalSlidesTheRowBack() =
        show({ Rows(refuse = true) }) {
            val resting = screen.bounds("Goes")
            swipeAndSettle("Goes", resting, 1)
        }

    @Test
    fun aRefusedRowAsksAgainOnEverySwipe() =
        show({ Rows(refuse = true) }) {
            val resting = screen.bounds("Goes")
            swipeAndSettle("Goes", resting, 1)
            swipeAndSettle("Goes", resting, 2)
            swipeAndSettle("Goes", resting, 3, toEnd = true)
            swipeAndSettle("Goes", resting, 4, toEnd = true)
        }

    @Test
    fun aRowBroughtBackCanBeSwipedAwayAgain() =
        show({ Rows(refuse = false) }) {
            val resting = screen.bounds("Goes")
            listOf(false, false, true, true).forEachIndexed { swipe, toEnd ->
                screen.swipeAway("Goes", toEnd)
                screen.until("the row gone", UI_WAIT_MS) { true.takeIf { screen.find("Goes") == null } }
                Thread.sleep(QUIET_MS)
                assertEquals(swipe + 1, removals.intValue)
                InstrumentationRegistry.getInstrumentation().runOnMainSync { rows.value = listOf("Goes", "Stays") }
                awaitResting("Goes", resting)
            }
        }

    @Composable
    private fun Rows(refuse: Boolean) {
        LazyColumn(Modifier.padding(top = 200.dp)) {
            items(rows.value, key = { it }) { row ->
                SwipeToRemove(onRemove = {
                    removals.intValue++
                    if (!refuse) rows.value = rows.value - row
                }) {
                    Text(row, Modifier.fillMaxWidth().padding(24.dp))
                }
            }
        }
    }

    private fun swipeAndSettle(
        label: String,
        resting: Rect,
        calls: Int,
        toEnd: Boolean = false,
    ) {
        screen.swipeAway(label, toEnd)
        Thread.sleep(QUIET_MS)
        awaitResting(label, resting)
        assertEquals(calls, removals.intValue)
    }

    private fun awaitResting(
        label: String,
        resting: Rect,
    ) {
        screen.until("the row back in place", UI_WAIT_MS) {
            screen.find(label)?.takeIf { screen.bounds(label) == resting }
        }
    }

    private fun show(
        content: @Composable () -> Unit,
        check: () -> Unit,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> activity.setContent { MusicPlayerTheme { content() } } }
            check()
        }
    }
}
