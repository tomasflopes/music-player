package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.SongReader

object QueueRestorer {
    private const val LOOKUP_CHUNK = 5_000

    suspend fun load(
        store: QueueStore,
        songs: SongReader,
    ): SavedQueue? {
        val saved = runCatching { store.load() }.getOrNull() ?: return null
        val inLibrary =
            runCatching {
                val ids =
                    saved.snapshot.entries
                        .map { it.ref.songId }
                        .distinct()
                ids
                    .chunked(LOOKUP_CHUNK)
                    .flatMap { songs.songsByIds(it) }
                    .map { it.id }
                    .toSet()
            }.getOrNull()
        return inLibrary?.let { resolve(saved, it) }
    }

    fun resolve(
        saved: SavedQueue,
        inLibrary: Set<SongId>,
    ): SavedQueue? {
        val snapshot = saved.snapshot
        val kept = snapshot.entries.filter { it.ref.songId in inLibrary }
        if (kept.isEmpty()) return null
        val before = snapshot.entries.take(maxOf(snapshot.index, 0)).count { it.ref.songId in inLibrary }
        val currentKept = snapshot.entries.getOrNull(snapshot.index)?.let { it.ref.songId in inLibrary } == true
        val resolved =
            snapshot.copy(
                entries = kept,
                originalOrder = snapshot.originalOrder.filter { it.songId in inLibrary },
                index = before.coerceAtMost(kept.lastIndex),
            )
        return SavedQueue(resolved, if (currentKept) saved.positionMs else 0L)
    }
}
