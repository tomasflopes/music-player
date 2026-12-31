package dev.tomasflopes.musicplayer

import android.Manifest
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.LazyColumn
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.playlists.SuggestionPlayback
import dev.tomasflopes.musicplayer.ui.playlists.suggestionsBlock
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class SuggestionRowsTest {
    private val screen = Screen()
    private val song =
        Song(
            id = SongId(1),
            title = "Far Harbour",
            artistId = ArtistId(1),
            artistName = "Ada Lark",
            albumId = null,
            albumTitle = null,
            albumArtist = null,
            trackNumber = null,
            discNumber = null,
            durationMs = 1_000,
            volumeName = "external_primary",
            path = "Music/far.mp3",
            fileName = "far.mp3",
            folderPath = "Music",
            dateAddedEpochSec = 0,
            contentUri = "content://media/1",
            hasCover = false,
        )

    private fun show(
        playback: SuggestionPlayback?,
        check: () -> Unit,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MusicPlayerTheme { LazyColumn { suggestionsBlock(listOf(song), {}, {}, playback) } }
                }
            }
            check()
        }
    }

    private fun rowOf(label: String): AccessibilityNodeInfo? {
        var node: AccessibilityNodeInfo? = screen.waitFor(label)
        while (node != null && !node.isClickable) node = node.parent
        return node
    }

    @Test
    fun aRowSaysThatATapPlaysAndKeepsItsButtons() {
        val played = AtomicBoolean()
        show(SuggestionPlayback({ played.set(true) }, {}, {})) {
            val row = checkNotNull(rowOf("Far Harbour")) { "the row is not clickable" }
            check(row.actionList.any { it.label == "Play" }) { "no Play action" }
            check(row.actionList.any { it.label == "Song actions" }) { "no Song actions action" }
            screen.waitFor("Add Far Harbour to the playlist")
            screen.waitFor("Dismiss Far Harbour")
            row.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            screen.until<Boolean>("the song played", UI_WAIT_MS) { played.get().takeIf { it } }
        }
    }

    @Test
    fun thePickersRowsAreNotClickable() {
        show(playback = null) {
            assertNull(rowOf("Far Harbour"))
        }
    }
}
