package dev.tomasflopes.musicplayer.ui.playlists

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.components.SongMenu
import dev.tomasflopes.musicplayer.ui.components.SongRow

fun LazyListScope.suggestionsBlock(
    songs: List<Song>,
    onAdd: (Song) -> Unit,
    onDismiss: (Song) -> Unit,
    playback: SuggestionPlayback? = null,
) {
    if (songs.isEmpty()) return
    item(key = "suggestions-header") { SectionHeader("Suggested for this playlist") }
    items(songs.size, key = { "suggested-${songs[it].id.value}" }) { index ->
        val song = songs[index]
        var menu by remember { mutableStateOf(false) }
        SongRow(
            showsPlaying = playback != null,
            song = song,
            onClick = playback?.let { { it.onPlay(song) } },
            onClickLabel = "Play",
            onLongClick = playback?.let { { menu = true } },
            onLongClickLabel = "Song actions",
            trailing = {
                Row {
                    IconButton(onClick = { onAdd(song) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add ${song.title} to the playlist")
                    }
                    IconButton(onClick = { onDismiss(song) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss ${song.title}")
                    }
                }
            },
        )
        if (playback != null) {
            SongMenu(
                song,
                menu,
                onDismiss = { menu = false },
                onPlayNext = { playback.onPlayNext(song) },
                onAddToQueue = { playback.onAddToQueue(song) },
            )
        }
    }
}
