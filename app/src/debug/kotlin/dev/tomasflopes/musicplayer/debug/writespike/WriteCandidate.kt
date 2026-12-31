package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Intent
import android.content.IntentSender
import java.io.OutputStream

interface WriteCandidate {
    val id: String

    fun access(): AccessState

    suspend fun consentFor(batch: WriteBatch): IntentSender?

    suspend fun add(
        path: String,
        content: SpikeContent,
    )

    suspend fun replace(
        path: String,
        content: SpikeContent,
    )

    suspend fun delete(path: String)
}

interface StoppableCandidate : WriteCandidate {
    suspend fun replaceStopping(
        path: String,
        content: SpikeContent,
        between: suspend () -> Unit,
    )
}

interface RecoverableCandidate : StoppableCandidate {
    suspend fun recover(
        path: String,
        size: Long,
    ): List<String>
}

interface RenameProbe {
    suspend fun probeRename(
        path: String,
        content: SpikeContent,
    ): String
}

sealed interface AccessState {
    data object Ready : AccessState

    data class NeedsScreen(
        val intent: Intent,
        val label: String,
    ) : AccessState

    data class Blocked(
        val reason: String,
    ) : AccessState
}

data class WriteBatch(
    val kind: Kind,
    val paths: List<String>,
) {
    enum class Kind { REPLACE, DELETE }
}

interface SpikeContent {
    val size: Long

    fun writeTo(out: OutputStream)
}
