package dev.tomasflopes.musicplayer.ui.stats

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodKind
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PERIOD_KEY = "period"

/**
 * The Stats screen (ADR 0167): one period at a time, the current month at first, kept across rotation and leaving
 * the tab.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val source: PeriodStatsSource,
        private val resolver: WrappedDataResolver,
        private val playback: PlaybackController,
        cards: Set<@JvmSuppressWildcards WrappedCard>,
    ) : ViewModel() {
        val cards: List<WrappedCard> = cards.sortedWith(compareBy({ it.order }, { it.id }))

        val currentMonth: StatsPeriod.Month = source.currentMonth() as StatsPeriod.Month
        private val currentYear = StatsPeriod.Year(currentMonth.value.year)

        private val key = savedState.getStateFlow(PERIOD_KEY, currentMonth.key)

        val period: StateFlow<StatsPeriod> =
            key.map(::periodOf).stateIn(viewModelScope, SharingStarted.Eagerly, periodOf(key.value))

        /** Newest first, the current one included. */
        val months: StateFlow<List<StatsPeriod>> =
            source
                .observePastMonths()
                .map { listOf<StatsPeriod>(currentMonth) + it }
                .stateIn(viewModelScope, WhileSubscribed, listOf(currentMonth))

        val years: StateFlow<List<StatsPeriod>> =
            source
                .observeYears()
                .map { it.ifEmpty { listOf(currentYear) } }
                .stateIn(viewModelScope, WhileSubscribed, listOf(currentYear))

        /** Keeps the last period's numbers until the next one's are in, so nothing flashes. */
        val state: StateFlow<WrappedState> =
            period
                .flatMapLatest { shown ->
                    val running = shown == currentMonth || shown == currentYear
                    source.observeWrapped(shown, resolver).map {
                        WrappedState.Ready(it.data.copy(running = running, closed = source.isClosed(shown)))
                    }
                }.stateIn(viewModelScope, WhileSubscribed, WrappedState.Loading)

        private fun periodOf(key: String): StatsPeriod = StatsPeriod.parse(key) ?: currentMonth

        fun show(period: StatsPeriod) {
            savedState[PERIOD_KEY] = period.key
        }

        fun showCurrentMonth() = show(currentMonth)

        /** Month to Year opens the year of the month on screen; Year to Month the last month worth seeing. */
        fun switchTo(kind: PeriodKind) {
            when (val shown = period.value) {
                is StatsPeriod.Month -> if (kind == PeriodKind.YEAR) show(StatsPeriod.Year(shown.value.year))
                is StatsPeriod.Year ->
                    if (kind == PeriodKind.MONTH) {
                        val bars =
                            (state.value as? WrappedState.Ready)
                                ?.data
                                ?.stats
                                ?.takeIf { it.period == shown }
                                ?.bars
                        show(StatsStepper.monthOf(shown.value, currentMonth.value, bars))
                    }
            }
        }

        fun playTop(
            period: StatsPeriod,
            from: SongId?,
        ) {
            viewModelScope.launch { playback.playTopSongs(period, source, resolver, from) }
        }

        fun playNext(song: Song) = playback.playNext(listOf(song.ref))

        fun addToQueue(song: Song) = playback.addToQueue(listOf(song.ref))
    }
