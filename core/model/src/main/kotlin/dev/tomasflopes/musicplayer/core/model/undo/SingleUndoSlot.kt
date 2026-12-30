package dev.tomasflopes.musicplayer.core.model.undo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import java.util.concurrent.atomic.AtomicLong

class SingleUndoSlot : UndoSlot {
    private val nextId = AtomicLong(1)
    private var held: Offer? = null
    private val _pending = MutableStateFlow<PendingUndo?>(null)
    override val pending: StateFlow<PendingUndo?> = _pending.asStateFlow()

    override fun offer(
        message: String,
        usable: Flow<Boolean>,
        undo: suspend () -> Unit,
    ): PendingUndo {
        val offer = PendingUndo(nextId.getAndIncrement(), message)
        synchronized(this) {
            held = Offer(offer, usable, undo)
            _pending.value = offer
        }
        return offer
    }

    override suspend fun undo(id: Long): Boolean {
        val run = take(id) ?: return false
        run()
        return true
    }

    override fun expire(id: Long) {
        take(id)
    }

    override suspend fun withdrawWhenUseless(id: Long) {
        val usable = synchronized(this) { held?.takeIf { it.pending.id == id }?.usable } ?: return
        if (usable.firstOrNull { !it } != null) expire(id)
    }

    private fun take(id: Long): (suspend () -> Unit)? =
        synchronized(this) {
            val current = held
            if (current == null || current.pending.id != id) return null
            held = null
            _pending.value = null
            current.undo
        }

    private class Offer(
        val pending: PendingUndo,
        val usable: Flow<Boolean>,
        val undo: suspend () -> Unit,
    )
}
