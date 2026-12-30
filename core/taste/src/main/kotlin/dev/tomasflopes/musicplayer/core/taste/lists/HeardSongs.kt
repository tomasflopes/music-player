package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.coroutines.CoroutineContext

/**
 * [HeardRule] over the whole log, of any age. It reads every row again on each change (ADR 0143), so it runs on
 * [computeOn].
 */
class HeardSongs(
    private val events: PlayEventSource,
    private val rule: HeardRule,
    private val computeOn: CoroutineContext = Dispatchers.Default,
) : HeardSongSource {
    override fun observeHeardIds(): Flow<Set<SongId>> =
        events
            .observeSince(0)
            .map { rule.heard(it) }
            .distinctUntilChanged()
            .flowOn(computeOn)
}
