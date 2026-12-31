package dev.tomasflopes.musicplayer.playback.crossfade

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlan
import kotlinx.coroutines.CoroutineScope

class PlannedTransition(
    val incoming: MediaItem,
    val decision: CrossfadeDecision,
    val outgoingDurationMs: Long,
    val overlap: TransitionPlan.Overlap? = null,
    val fallback: CrossfadeDecision = decision,
) {
    fun phaseSix() = PlannedTransition(incoming, fallback, outgoingDurationMs)
}

interface CrossfadeHost {
    val activePlayer: ExoPlayer

    suspend fun planNext(): PlannedTransition?

    suspend fun fadeStarted(incoming: ExoPlayer)

    suspend fun fadeFinished()
}

interface CrossfadeEngine {
    fun attach(host: CrossfadeHost)

    fun invalidate()

    fun onPlayingChanged(playing: Boolean)

    fun release()
}

fun interface CrossfadeEngineFactory {
    fun create(
        context: Context,
        scope: CoroutineScope,
    ): CrossfadeEngine
}
