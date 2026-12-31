package dev.tomasflopes.musicplayer.core.model.undo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

data class PendingUndo(
    val id: Long,
    val message: String,
)

interface UndoSlot {
    val pending: StateFlow<PendingUndo?>

    fun offer(
        message: String,
        usable: Flow<Boolean> = flowOf(true),
        undo: suspend () -> Unit,
    ): PendingUndo

    suspend fun undo(id: Long): Boolean

    fun expire(id: Long)

    suspend fun withdrawWhenUseless(id: Long)
}
