package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.SongMenu
import dev.tomasflopes.musicplayer.ui.stats.RankedSong
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import dev.tomasflopes.musicplayer.ui.theme.tabular
import javax.inject.Inject

class TopSongsCard
    @Inject
    constructor() : WrappedCard {
        override val id = "top_songs"
        override val order = 30

        override fun hasContent(data: WrappedData) = data.topSongs.isNotEmpty()

        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            Column(modifier.fillMaxWidth()) {
                SectionTitle("Top songs")
                data.topSongs.forEachIndexed { index, ranked ->
                    SongLine(index + 1, ranked, actions)
                }
            }
        }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongLine(
    rank: Int,
    ranked: RankedSong,
    actions: StatsActions,
) {
    var menu by remember { mutableStateOf(false) }
    val song = ranked.song
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { menu = true }, onLongClickLabel = "Song actions")
            .heightIn(min = 60.dp)
            .padding(vertical = Spacing.xxxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank.toString(),
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = quiet(),
            modifier = Modifier.widthIn(min = 26.dp),
        )
        AlbumArt(song, ArtSize.row)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xs)) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artistName,
                style = MaterialTheme.typography.bodySmall,
                color = quiet(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(countText(ranked.count, "play"), style = MaterialTheme.typography.bodyMedium.tabular(), color = quiet())
    }
    SongMenu(
        songId = song.id,
        open = menu,
        onDismiss = { menu = false },
        onPlayNext = { actions.playNext(song) },
        onAddToQueue = { actions.addToQueue(song) },
    )
}
