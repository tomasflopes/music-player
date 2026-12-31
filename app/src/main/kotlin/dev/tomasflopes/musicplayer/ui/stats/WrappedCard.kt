package dev.tomasflopes.musicplayer.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod

class StatsActions(
    val openArtist: (ArtistId) -> Unit = {},
    val openAlbum: (AlbumId) -> Unit = {},
    val playNext: (Song) -> Unit = {},
    val addToQueue: (Song) -> Unit = {},
    val openStory: (StatsPeriod) -> Unit = {},
    val playTop: (StatsPeriod, SongId?) -> Unit = { _, _ -> },
)

interface WrappedCard {
    val id: String

    val order: Int

    fun hasContent(data: WrappedData): Boolean

    @Composable
    fun Content(
        data: WrappedData,
        actions: StatsActions,
        modifier: Modifier,
    )
}
