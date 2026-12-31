package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.selection.SelectionState
import dev.tomasflopes.musicplayer.ui.theme.Spacing

@Composable
internal fun SelectableSongRow(
    song: Song,
    selection: SelectionState<SongId>,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    leading: @Composable (PlayingMark?) -> Unit = { SongCover(song, it) },
    subtitle: String? = song.subtitle(),
    verticalPadding: Dp = Spacing.xxs,
    beforeMenu: @Composable () -> Unit = {},
    onPlay: () -> Unit,
) {
    SongRow(
        song = song,
        onClick = { selection.onTap(song.id, onPlay) },
        onLongClick = { selection.onLongPress(song.id) },
        selected = selection.isSelected(song.id),
        leading = leading,
        subtitle = subtitle,
        verticalPadding = verticalPadding,
        trailing = {
            beforeMenu()
            SongMenuButton(
                song = song,
                onPlayNext = { onPlayNext(song) },
                onAddToQueue = { onAddToQueue(song) },
            )
        },
    )
}
