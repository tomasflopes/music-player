package dev.tomasflopes.musicplayer.ui.components

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.playback.PlaybackState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

fun Flow<PlaybackState>.sameQueue(epoch: Int): Flow<Boolean> = map { it.epoch == epoch }

fun Flow<PlaybackState>.canDragBack(
    epoch: Int,
    from: Int,
    to: Int,
    song: SongId,
): Flow<Boolean> =
    flow {
        var seen = false
        collect { state ->
            val now = state.holdsForDrag(from, to, song)
            seen = seen || now
            emit(state.epoch == epoch && (now || !seen))
        }
    }

private fun PlaybackState.holdsForDrag(
    from: Int,
    to: Int,
    song: SongId,
): Boolean {
    val row = upcomingIndices.indexOf(to)
    if (upcoming.getOrNull(row)?.id != song) return false
    val groupStart = if (isManualUpcoming(row)) 0 else manualUpcoming
    return from > to || row > groupStart
}
