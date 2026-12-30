package dev.tomasflopes.musicplayer.data.repo

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn

/**
 * The mapped library kept in memory and shared by everyone (ADR 0151). Only [observeSongs] differs from [source]:
 * it is read and mapped once per change, on [scope]'s dispatcher, from the first use for the rest of the process.
 * Right after a write it may still give the previous list, until the rebuild is done. A failed read is reported to
 * [onError] and tried again after [RETRY_MS]; until then the last list stays.
 */
class SharedSongReader(
    private val source: SongReader,
    scope: CoroutineScope,
    onError: (Throwable) -> Unit,
) : SongReader by source {
    private val library: Flow<List<Song>> =
        source
            .observeSongs()
            .retryWhen { cause, _ ->
                onError(cause)
                delay(RETRY_MS)
                cause is Exception
            }.conflate()
            // Not WhileSubscribed: with a kept replay, first() would give the old list after an unwatched change.
            .shareIn(scope, SharingStarted.Lazily, replay = 1)

    override fun observeSongs(): Flow<List<Song>> = library

    companion object {
        const val RETRY_MS = 5_000L
    }
}
