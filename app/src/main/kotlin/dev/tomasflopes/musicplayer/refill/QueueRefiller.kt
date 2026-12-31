package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class QueueRefiller(
    private val signals: Flow<RefillSignal?>,
    private val sources: () -> Set<RefillSource>,
    private val playback: PlaybackController,
    private val scope: CoroutineScope,
    private val onFailure: (RefillSignal, Throwable) -> Unit = { _, _ -> },
) {
    private var gaveNothing: Pair<RefillSeed, Int>? = null

    fun start() {
        scope.launch {
            signals.distinctUntilChanged().collectLatest { signal -> if (signal != null) refill(signal) }
        }
    }

    private suspend fun refill(signal: RefillSignal) {
        try {
            val source = dueSource(signal) ?: return
            val batch = source.batch(signal)
            if (batch.songs.isEmpty()) {
                gaveNothing = signal.seed to signal.epoch
            } else {
                playback.appendBatch(batch.songs.map(Song::ref), signal.seed, signal.epoch, batch.source)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception, // a failed refill must not crash
        ) {
            onFailure(signal, e)
        }
    }

    private suspend fun dueSource(signal: RefillSignal): RefillSource? {
        if (gaveNothing == signal.seed to signal.epoch) return null
        return sources()
            .firstOrNull { it.handles(signal.seed) }
            ?.takeIf { signal.nonManualAhead <= it.lowWater && it.enabled() }
    }
}
