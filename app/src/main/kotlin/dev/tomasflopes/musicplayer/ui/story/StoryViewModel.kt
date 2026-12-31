package dev.tomasflopes.musicplayer.ui.story

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.stats.WrappedDataResolver
import dev.tomasflopes.musicplayer.ui.stats.artistCoverSong
import dev.tomasflopes.musicplayer.ui.stats.playTopSongs
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StoryViewModel
    @Inject
    constructor(
        savedState: SavedStateHandle,
        private val source: PeriodStatsSource,
        private val resolver: WrappedDataResolver,
        private val playback: PlaybackController,
        pages: Set<@JvmSuppressWildcards StoryPage>,
    ) : ViewModel() {
        val pages: List<StoryPage> = pages.sortedWith(compareBy({ it.order }, { it.id }))

        val period: StatsPeriod =
            savedState.get<String>(StoryRoute.ARG_KEY)?.let(StatsPeriod::parse) ?: source.currentMonth()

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

        fun playTop(onStarted: () -> Unit) {
            viewModelScope.launch {
                playback.playTopSongs(period, source, resolver)
                onStarted()
            }
        }
    }
