package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.runtime.Composable
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.selection.SelectionState

@Composable
internal fun SelectableSongRow(
    song: Song,
    selection: SelectionState<SongId>,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlay: () -> Unit,
) {
    SongRow(
        song = song,
        onClick = { selection.onTap(song.id, onPlay) },
        onLongClick = { selection.onLongPress(song.id) },
        selected = selection.isSelected(song.id),
        trailing = {
            SongMenuButton(
                song = song,
                onPlayNext = { onPlayNext(song) },
                onAddToQueue = { onAddToQueue(song) },
            )
        },
    )
}
