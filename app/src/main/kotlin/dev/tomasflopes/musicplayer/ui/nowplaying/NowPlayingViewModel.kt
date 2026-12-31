package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.undo.UndoSlot
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.ui.components.canDragBack
import dev.tomasflopes.musicplayer.ui.components.sameQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class NowPlayingViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val undo: UndoSlot,
    ) : ViewModel() {
        val state: StateFlow<PlaybackState> = playback.state

        val position: Flow<PlaybackPosition> = playback.position

        fun togglePlayPause() = playback.togglePlayPause()

        fun next() = playback.next()

        fun previous() = playback.previous()

        fun seekTo(positionMs: Long) = playback.seekTo(positionMs)

        fun jumpToUpcoming(index: Int) = playback.jumpToUpcoming(index)

        fun jumpTo(
            index: Int,
            song: Song,
        ) = playback.jumpToQueueIndex(index, song.id)

        fun remove(
            index: Int,
            song: Song,
        ) {
            val epoch = state.value.epoch
            val removed = playback.removeFromQueue(index, song.id) ?: return
            undo.offer("Removed \"${song.title}\" from the queue", state.sameQueue(epoch)) {
                playback.restoreToQueue(removed)
            }
        }

        fun move(
            fromRow: Int,
            toRow: Int,
        ) {
            val shown = state.value
            val song = shown.upcoming.getOrNull(fromRow) ?: return
            val group =
                if (fromRow < shown.manualUpcoming) {
                    0 until shown.manualUpcoming
                } else {
                    shown.manualUpcoming until shown.upcoming.size
                }
            val target = toRow.coerceIn(group.first, group.last)
            val from = shown.upcomingIndices.getOrElse(fromRow) { -1 }
            val to = shown.upcomingIndices.getOrElse(target) { -1 }
            if (target == fromRow || minOf(from, to) < 0) return
            playback.moveInQueue(from, to, song.id)
            undo.offer("Moved \"${song.title}\" in the queue", state.canDragBack(shown.epoch, from, to, song.id)) {
                playback.moveInQueue(to, from, song.id)
            }
        }

        fun toggleShuffle() = playback.setShuffle(!state.value.shuffle)

        fun cycleRepeatMode() = playback.cycleRepeatMode()
    }
