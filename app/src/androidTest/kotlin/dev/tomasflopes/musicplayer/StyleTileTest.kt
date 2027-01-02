package dev.tomasflopes.musicplayer

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.ui.components.StyleTile
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import dev.tomasflopes.musicplayer.ui.theme.Palette
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class StyleTileTest {
    private val screen = Screen()

    private companion object {
        const val NEARLY = 14
    }

    @Test
    fun everyDrawingShowsOnItsTile() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        val ids = Palette.mixes.keys.toList()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme {
                        Column(Modifier.systemBarsPadding()) {
                            ids.chunked(2).forEach { pair ->
                                Row { pair.forEach { StyleTile(it, "Mix $it", {}, Modifier.weight(1f)) } }
                            }
                        }
                    }
                }
            }
            ids.forEach { screen.waitFor("Mix $it") }
            screen.until("every drawing on screen", UI_WAIT_MS) {
                val shot = instrumentation.uiAutomation.takeScreenshot()
                ids
                    .all { id ->
                        val colours = Palette.mixes.getValue(id)
                        shot.shows(colours.light.toArgb()) || shot.shows(colours.mid.toArgb())
                    }.takeIf { it }
            }
        }
    }

    private fun Bitmap.shows(colour: Int): Boolean {
        val pixels = IntArray(width * height)
        copy(Bitmap.Config.ARGB_8888, false).getPixels(pixels, 0, width, 0, 0, width, height)
        return pixels.any { pixel ->
            (0..16 step 8).all { abs((pixel shr it and 0xFF) - (colour shr it and 0xFF)) <= NEARLY }
        }
    }
}
