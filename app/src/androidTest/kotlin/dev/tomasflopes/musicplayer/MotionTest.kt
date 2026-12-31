package dev.tomasflopes.musicplayer

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.components.PlayingBars
import dev.tomasflopes.musicplayer.ui.components.PlayingMark
import dev.tomasflopes.musicplayer.ui.nowplaying.SongCrossfade
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val SETTLED_MS = 600L
private const val FRAME_GAP_MS = 270L
private const val SKIP_GAP_MS = 60L

@RunWith(AndroidJUnit4::class)
class MotionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val screen = Screen()

    @Test
    fun theBarsMoveWhilePlaying() = show({ PlayingBars(PlayingMark.PLAYING) }) { assert(distinctFrames("Playing") > 1) }

    @Test
    fun theBarsStandStillWhilePaused() =
        show({ PlayingBars(PlayingMark.PAUSED) }) { assertEquals(1, distinctFrames("Paused")) }

    @Test
    fun theBarsStandStillWithAnimationsOff() =
        show({ PlayingBars(PlayingMark.PLAYING) }) {
            animatorScale(0)
            try {
                assertEquals(1, distinctFrames("Playing"))
            } finally {
                animatorScale(1)
            }
        }

    @Test
    fun afterFastSkipsOnlyTheLastSongShows() {
        var song by mutableStateOf(song(1))
        show({ SongCrossfade(song, changesWhen = { it.id }) { Text(it.title) } }) {
            screen.waitFor("Song 1")
            (2L..5L).forEach {
                instrumentation.runOnMainSync { song = song(it) }
                Thread.sleep(SKIP_GAP_MS)
            }
            Thread.sleep(SETTLED_MS)
            screen.waitFor("Song 5")
            (1..4).forEach { assertNull(screen.find("Song $it")) }
        }
    }

    private fun show(
        content: @Composable () -> Unit,
        check: () -> Unit,
    ) {
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme {
                        Box(Modifier.padding(64.dp)) { content() }
                    }
                }
            }
            check()
        }
    }

    private fun distinctFrames(label: String): Int {
        val bounds = Rect().also(screen.waitFor(label)::getBoundsInScreen)
        Thread.sleep(SETTLED_MS)
        val frames =
            List(3) {
                Thread.sleep(FRAME_GAP_MS)
                val shot = instrumentation.uiAutomation.takeScreenshot()
                Bitmap.createBitmap(shot, bounds.left, bounds.top, bounds.width(), bounds.height())
            }
        val distinct =
            frames.fold(emptyList<Bitmap>()) { seen, frame ->
                if (seen.any { it.sameAs(frame) }) seen else seen + frame
            }
        return distinct.size
    }

    private fun animatorScale(scale: Int) {
        val command = "settings put global animator_duration_scale $scale"
        ParcelFileDescriptor
            .AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
    }

    private fun song(number: Long) =
        Song(
            id = SongId(number),
            title = "Song $number",
            artistId = ArtistId(1),
            artistName = "Artist",
            albumId = null,
            albumTitle = null,
            albumArtist = null,
            trackNumber = null,
            discNumber = null,
            durationMs = 0,
            volumeName = "external_primary",
            path = "Music/$number.mp3",
            fileName = "$number.mp3",
            folderPath = "Music",
            dateAddedEpochSec = 0,
            contentUri = "content://test/$number",
            hasCover = false,
        )
}
