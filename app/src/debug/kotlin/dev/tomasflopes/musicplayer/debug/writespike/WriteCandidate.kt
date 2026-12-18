package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Intent
import android.content.IntentSender
import java.io.OutputStream

/** One way of writing to the music folder. Paths are relative to Music/zz-sync-spike/ and spelled as on disk. */
interface WriteCandidate {
    val id: String

    fun access(): AccessState

    /** Null: no system screen needed. */
    suspend fun consentFor(batch: WriteBatch): IntentSender?

    suspend fun add(
        path: String,
        content: SpikeContent,
    )

    suspend fun replace(
        path: String,
        content: SpikeContent,
    )

    /** Does nothing if the request of [consentFor] already deleted it. */
    suspend fun delete(path: String)
}

/** Debug hook for the kill test: [between] runs between the two steps of a replace. */
interface StoppableCandidate : WriteCandidate {
    suspend fun replaceStopping(
        path: String,
        content: SpikeContent,
        between: suspend () -> Unit,
    )
}

/** A candidate that can finish a replace that a kill cut in two (ADR 0122). */
interface RecoverableCandidate : StoppableCandidate {
    /**
     * Runs the recovery of a sync start for one song of [size] bytes: partials, plan, commit. Returns report lines.
     * Only commits: a resume or a discard would need a download, which the test must not need.
     */
    suspend fun recover(
        path: String,
        size: Long,
    ): List<String>
}

/** The extra, untimed question for candidates that hold a per-file grant: does a rename over the target work? */
interface RenameProbe {
    /** Returns "ok" or throws. */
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

    /** A stronger access is on. */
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
