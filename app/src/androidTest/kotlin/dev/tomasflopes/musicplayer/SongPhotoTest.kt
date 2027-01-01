package dev.tomasflopes.musicplayer

import android.Manifest
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImage
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageChain
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageResolver
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageSource
import dev.tomasflopes.musicplayer.core.artistimage.ArtistRef
import dev.tomasflopes.musicplayer.core.artistimage.SourceResult
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.art.ArtistImageHost
import dev.tomasflopes.musicplayer.ui.art.GalleryImageStore
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.util.concurrent.ConcurrentLinkedQueue

@RunWith(AndroidJUnit4::class)
class SongPhotoTest {
    private val screen = Screen()
    private val asked = ConcurrentLinkedQueue<ArtistId>()

    @Test
    fun onlyALargeTileWithoutACoverLooksItsArtistUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.READ_MEDIA_AUDIO)
        val source =
            object : ArtistImageSource {
                override val priority = 0

                override suspend fun find(artist: ArtistRef): SourceResult {
                    asked += artist.id
                    return SourceResult.Found(ArtistImage.Remote("about:blank"))
                }
            }
        val host =
            ArtistImageHost(
                ArtistImageResolver(ArtistImageChain(listOf(source)), CoroutineScope(Dispatchers.Default)),
                ImageLoader.Builder(context).build(),
                GalleryImageStore(context, Clock.systemUTC()),
            )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalArtistImageHost provides host) {
                        MusicPlayerTheme {
                            androidx.compose.foundation.layout.Column {
                                AlbumArt(song(1), 52.dp)
                                AlbumArt(song(2), 160.dp)
                                androidx.compose.material3.Text("shown", Modifier.testTag("shown"))
                            }
                        }
                    }
                }
            }
            screen.until("the large tile to look up", UI_WAIT_MS) { asked.isNotEmpty().takeIf { it } }
            screen.waitFor("shown")
            assertEquals(listOf(ArtistId(2)), asked.toList())
        }
    }

    private fun song(id: Long) =
        Song(
            id = SongId(id),
            title = "Song $id",
            artistId = ArtistId(id),
            artistName = "Artist $id",
            albumId = null,
            albumTitle = null,
            albumArtist = null,
            trackNumber = null,
            discNumber = null,
            durationMs = 1,
            volumeName = "external_primary",
            path = "$id",
            fileName = "$id.mp3",
            folderPath = "",
            dateAddedEpochSec = 0,
            contentUri = "content://none/$id",
            hasCover = false,
        )
}
