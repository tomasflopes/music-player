package dev.tomasflopes.musicplayer

import android.Manifest
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.ui.mixes.PickableArtistRow
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import org.junit.Test
import org.junit.runner.RunWith

/** An artist among the mix editor's matches shows that it is picked, and a tap on the row unpicks it. */
@RunWith(AndroidJUnit4::class)
class PickableArtistRowTest {
    private val screen = Screen()

    @Test
    fun aPickedArtistShowsItAndATapUnpicksIt() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme {
                        var picked by remember { mutableStateOf(true) }
                        val artist = Artist(ArtistId(1), "Ada Lark", songCount = 2, albumCount = 1)
                        PickableArtistRow(artist, picked) { picked = !picked }
                    }
                }
            }
            screen.until("a ticked box", UI_WAIT_MS) { screen.findChecked(true) }
            screen.click(screen.waitFor("Ada Lark"))
            screen.until("an unticked box", UI_WAIT_MS) { screen.findChecked(false) }
        }
    }
}
