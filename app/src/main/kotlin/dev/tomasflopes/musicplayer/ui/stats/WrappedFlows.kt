package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal fun PeriodStatsSource.observeWrapped(
    period: StatsPeriod,
    resolver: WrappedDataResolver,
): Flow<WrappedState.Ready> = observe(period).map { WrappedState.Ready(resolver.resolve(it)) }
