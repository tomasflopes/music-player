package dev.tomasflopes.musicplayer.ui.components

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.playback.PlaybackState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** True while the queue is the one of [epoch]: not replaced, restored or steered since (ADR 0152). */
fun Flow<PlaybackState>.sameQueue(epoch: Int): Flow<Boolean> = map { it.epoch == epoch }

/**
 * True while [song], dragged to the place [to] of the queue of [epoch], can still be dragged back to [from]
 * (ADR 0081, 0152). The player applies a move a moment after it is asked, so before it has shown the song at [to]
 * only a new queue makes this false.
 */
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

/** A drag down that ended at the top of its group has nowhere to go back from. */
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
