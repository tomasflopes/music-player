package dev.tomasflopes.musicplayer.data.analysis

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * How long a song with an older `mac` profile waits for the computer instead of being queued (ADR 0149): the answer
 * is the oldest version still waited for by a phone that writes [own][from]; [own][from] itself means none.
 */
class MacWait
    @Inject
    constructor(
        private val active: ActiveProfilerVersion,
        private val store: ProfileRolloutStore,
    ) {
        suspend fun from(own: Int): Int = from(own, active.current(), store.completeImports.first())

        fun observeFrom(own: Int): Flow<Int> =
            combine(active.observe(), store.completeImports) { version, complete -> from(own, version, complete) }
                .distinctUntilChanged()

        /** A whole import of [own] ends the wait: what it did not bring, the computer does not have. */
        private fun from(
            own: Int,
            active: Int,
            complete: Set<Int>,
        ): Int = if (own in complete) own else active
    }
