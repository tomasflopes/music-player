package dev.tomasflopes.musicplayer.playback.queue

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal interface QueueSaving {
    fun changed()

    fun saveNow()

    fun saveBlocking()
}

internal object NoQueueSaving : QueueSaving {
    override fun changed() = Unit

    override fun saveNow() = Unit

    override fun saveBlocking() = Unit
}

// Capture the state on the caller's thread: the queue is not thread safe.
internal class QueueSaver(
    private val queue: PlayQueue,
    private val store: QueueStore,
    private val positionMs: () -> Long,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val debounceMs: Long,
) : QueueSaving {
    private var pending: Job? = null

    override fun changed() {
        pending?.cancel()
        pending =
            scope.launch {
                delay(debounceMs)
                write()
            }
    }

    override fun saveNow() {
        pending?.cancel()
        pending = scope.launch { write() }
    }

    override fun saveBlocking() {
        pending?.cancel()
        persist(capture())
    }

    private suspend fun write() {
        val saved = capture()
        withContext(io) { persist(saved) }
    }

    private fun capture(): SavedQueue? =
        if (queue.size == 0) null else SavedQueue(queue.snapshot(), positionMs().coerceAtLeast(0))

    private fun persist(saved: SavedQueue?) {
        runCatching { store.save(saved) }
    }
}
