package dev.tomasflopes.musicplayer.data.sync

import androidx.work.Data
import androidx.work.workDataOf
import dev.tomasflopes.musicplayer.core.sync.SyncPhase
import dev.tomasflopes.musicplayer.core.sync.SyncProgress

/** [SyncProgress] as WorkManager progress data. The file path stays out of it. */
internal fun SyncProgress.toData(): Data =
    workDataOf(
        "phase" to phase.name,
        "done" to done,
        "total" to total,
        "bytesDone" to bytesDone,
        "bytesTotal" to bytesTotal,
    )

internal fun Data.toSyncProgress(): SyncProgress? {
    val phase = getString("phase")?.let { name -> SyncPhase.entries.firstOrNull { it.name == name } } ?: return null
    return SyncProgress(
        phase,
        getInt("done", 0),
        getInt("total", 0),
        getLong("bytesDone", 0),
        getLong("bytesTotal", 0),
        null,
    )
}
