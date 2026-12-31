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

fun interface ShortcutSink {
    fun publish(shortcuts: List<HelperChoice>): Boolean
}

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
            @Suppress("TooGenericExceptionCaught") e: Exception, // a failed publish must not crash
        ) {
            onFailure(e)
        }
    }
}
