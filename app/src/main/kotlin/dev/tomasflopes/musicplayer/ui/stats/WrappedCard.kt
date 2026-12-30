package dev.tomasflopes.musicplayer.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod

/** What a card can ask the app to do. */
class StatsActions(
    val openArtist: (ArtistId) -> Unit = {},
    val openAlbum: (AlbumId) -> Unit = {},
    val playNext: (Song) -> Unit = {},
    val addToQueue: (Song) -> Unit = {},
    val openStory: (StatsPeriod) -> Unit = {},
    /** Plays the period's top songs, from the song tapped or from the best. */
    val playTop: (StatsPeriod, SongId?) -> Unit = { _, _ -> },
)

/**
 * One section of the Stats screen (design §7.10). New cards are new implementations registered with an `@IntoSet`
 * binding in `StatsModule`; the screen reads the set and never names a member (Guidelines §2.4). Each draws its
 * own form (ADR 0167).
 */
interface WrappedCard {
    val id: String

    /** Ascending: the card with the lowest order comes first. */
    val order: Int

    /** False when the period has nothing for this card; the screen then leaves it out. */
    fun hasContent(data: WrappedData): Boolean

    @Composable
    fun Content(
        data: WrappedData,
        actions: StatsActions,
        modifier: Modifier,
    )
}
