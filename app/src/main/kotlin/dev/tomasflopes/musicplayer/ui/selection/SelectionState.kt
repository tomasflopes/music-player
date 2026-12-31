package dev.tomasflopes.musicplayer.ui.selection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId

class SelectionState<T> {
    private var ids by mutableStateOf<Set<T>>(emptySet())

    val active: Boolean get() = ids.isNotEmpty()
    val count: Int get() = ids.size

    fun isSelected(id: T): Boolean = id in ids

    fun start(id: T) {
        ids = setOf(id)
    }

    fun toggle(id: T) {
        ids = if (id in ids) ids - id else ids + id
    }

    val selected: Set<T> get() = ids

    fun clear() {
        ids = emptySet()
    }

    fun onLongPress(id: T) = if (active) toggle(id) else start(id)

    fun onTap(
        id: T,
        action: () -> Unit,
    ) = if (active) toggle(id) else action()
}

fun SelectionState<SongId>.idsIn(songs: List<Song>): List<SongId> = songs.map { it.id }.filter { isSelected(it) }
