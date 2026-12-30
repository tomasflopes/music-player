package dev.tomasflopes.musicplayer.ui.story

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.stats.WrappedDataResolver
import dev.tomasflopes.musicplayer.ui.stats.artistCoverSong
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The story of the period named by the route. */
@HiltViewModel
class StoryViewModel
    @Inject
    constructor(
        savedState: SavedStateHandle,
        source: PeriodStatsSource,
        resolver: WrappedDataResolver,
        pages: Set<@JvmSuppressWildcards StoryPage>,
    ) : ViewModel() {
        val pages: List<StoryPage> = pages.sortedWith(compareBy({ it.order }, { it.id }))

        val period: StatsPeriod =
            savedState.get<String>(StoryRoute.ARG_KEY)?.let(StatsPeriod::parse) ?: source.currentMonth()

        /** Null while loading. */
        val data: StateFlow<StoryData?> =
            source
                .observe(period)
                .map { stats ->
                    val comeback =
                        stats.comeback?.let { resolver.rank(source.artistSongs(period, it.artistId)) }.orEmpty()
                    StoryData(
                        resolver.resolve(stats),
                        resolver.rank(source.topSongs(period)),
                        artistCoverSong(comeback),
                    )
                }.stateIn(viewModelScope, WhileSubscribed, null)
    }
