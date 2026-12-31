package dev.tomasflopes.musicplayer

import android.Manifest
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.ui.mixes.MixItem
import dev.tomasflopes.musicplayer.ui.mixes.MixTile
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class MixTileTest {
    private val screen = Screen()

    @Test
    fun editMixIsStillAnActionOfTheTile() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        val edited = AtomicBoolean()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme {
                        val mix = Mix(MixId(1), "Test", emptyList(), 0, 0)
                        MixTile(MixItem(mix, null), onPlay = {}, onEdit = { edited.set(true) })
                    }
                }
            }
            var node: AccessibilityNodeInfo? = screen.waitFor("Test")
            while (node != null && node.actionList.none { it.label == "Edit mix" }) node = node.parent
            checkNotNull(node) { "no Edit mix action" }.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
            screen.until("the editor asked for", UI_WAIT_MS) { edited.get().takeIf { it } }
        }
    }
}
