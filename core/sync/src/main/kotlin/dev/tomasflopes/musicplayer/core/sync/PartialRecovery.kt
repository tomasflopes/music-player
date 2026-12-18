package dev.tomasflopes.musicplayer.core.sync

sealed interface RecoveryStep {
    val partial: PartialFile

    data class Commit(
        override val partial: PartialFile,
    ) : RecoveryStep

    /** Append from [from] bytes, the partial's size. */
    data class Resume(
        override val partial: PartialFile,
        val from: Long,
    ) : RecoveryStep

    data class Discard(
        override val partial: PartialFile,
    ) : RecoveryStep
}

/** What to do with partials left by an earlier run (ADR 0122). Never deletes a song, only `.partial` files. */
object PartialRecovery {
    fun plan(
        partials: List<PartialFile>,
        manifest: Manifest,
    ): List<RecoveryStep> {
        val byPath = manifest.files.associateBy { it.path }
        return partials.map { p ->
            val m = byPath[p.path]
            when {
                m == null || m.modifiedMs != p.version || p.size > m.size -> RecoveryStep.Discard(p)
                p.size == m.size -> RecoveryStep.Commit(p)
                else -> RecoveryStep.Resume(p, p.size)
            }
        }
    }
}
