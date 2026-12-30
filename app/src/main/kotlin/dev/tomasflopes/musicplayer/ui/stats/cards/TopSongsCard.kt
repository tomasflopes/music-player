package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import dev.tomasflopes.musicplayer.ui.components.PlayingBars
import dev.tomasflopes.musicplayer.ui.components.SongMenu
import dev.tomasflopes.musicplayer.ui.components.marked
import dev.tomasflopes.musicplayer.ui.components.playingMark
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Top songs", Modifier.weight(1f))
                    FilledIconButton(
                        onClick = { actions.playTop(data.stats.period, null) },
                        modifier = Modifier.size(48.dp),
                        colors =
                            IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play your top songs")
                    }
                }
                data.topSongs.forEachIndexed { index, ranked ->
                    SongLine(index + 1, ranked, actions) { actions.playTop(data.stats.period, ranked.song.id) }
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
    onClick: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val song = ranked.song
    val mark = playingMark(song.id)
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = { menu = true }, onLongClickLabel = "Song actions")
            .heightIn(min = 60.dp)
            .padding(vertical = Spacing.xxxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.widthIn(min = 26.dp)) {
            if (mark != null) {
                PlayingBars(mark)
            } else {
                Text(rank.toString(), style = MaterialTheme.typography.bodyMedium.tabular(), color = quiet())
            }
        }
        AlbumArt(song, ArtSize.row)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xs)) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium.marked(mark),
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
        song = song,
        open = menu,
        onDismiss = { menu = false },
        onPlayNext = { actions.playNext(song) },
        onAddToQueue = { actions.addToQueue(song) },
    )
}
