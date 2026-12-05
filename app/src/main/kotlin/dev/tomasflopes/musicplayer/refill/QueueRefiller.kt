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

/**
 * Keeps a seeded queue (a mix, a single song chosen from Search, Discover or any shuffled queue) from running out
 * (ADR 0078, 0116). It collects only the
 * small [RefillSignal] the engine publishes on queue events; when the queue is at or below its source's low-water mark
 * it builds the next batch with the [RefillSource] that handles the seed and sends `appendBatch` with the epoch the
 * signal carried, so the engine drops a batch built for a queue that is gone.
 *
 * Nothing is read until a signal with a seed arrives: [sources] is only called then. A newer signal cancels a batch
 * still being built. A seed that gave nothing is not tried again in the same epoch (a song with no sound profile).
 *
 * @param signals the engine's refill signal, `null` when the queue is not seeded or repeat is on.
 * @param sources the sources, resolved lazily (their dependencies read the library).
 * @param onFailure told when building or sending a batch threw; the refiller carries on with the next signal, so one
 *   failed refill never stops refilling or takes the process down.
 */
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
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            onFailure(signal, e)
        }
    }

    /** The source that should extend the queue for [signal], or null when none is due. */
    private suspend fun dueSource(signal: RefillSignal): RefillSource? {
        if (gaveNothing == signal.seed to signal.epoch) return null
        return sources()
            .firstOrNull { it.handles(signal.seed) }
            ?.takeIf { signal.nonManualAhead <= it.lowWater && it.enabled() }
    }
}
