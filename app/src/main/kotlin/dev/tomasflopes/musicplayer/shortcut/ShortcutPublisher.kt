package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** Where the shortcuts go. */
fun interface ShortcutSink {
    /** Replaces them all; false when the system refused (its rate limit), so they are still the old ones. */
    fun publish(shortcuts: List<HelperChoice>): Boolean
}

/**
 * Keeps the app icon's shortcuts up to date. The system limits how often an app may set them, so it is asked only
 * when the list differs from the one it took last; a refused list is tried again at the next change or [refresh].
 *
 * @param changes emits whenever the list may differ; resolved lazily, inside [scope].
 */
class ShortcutPublisher(
    private val changes: () -> Flow<Any>,
    private val find: suspend () -> List<HelperChoice>,
    private val sink: ShortcutSink,
    private val scope: CoroutineScope,
    private val onFailure: (Throwable) -> Unit = {},
) {
    private val asked = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private var published: List<HelperChoice>? = null

    fun start() {
        scope.launch { merge(changes(), asked).conflate().collect { update() } }
    }

    /** The app came to the front, which lifts the system's limit. */
    fun refresh() {
        asked.tryEmit(Unit)
    }

    private suspend fun update() {
        try {
            val now = find()
            if (now != published && sink.publish(now)) published = now
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            onFailure(e)
        }
    }
}
