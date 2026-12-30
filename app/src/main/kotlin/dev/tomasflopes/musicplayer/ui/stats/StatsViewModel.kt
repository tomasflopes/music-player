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
import dev.tomasflopes.musicplayer.core.taste.stats.Periods
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PERIOD_KEY = "period"
private const val THIS_YEAR = "this-year"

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

        /** The clock's last reading; [keepCurrent] renews it. */
        private val readAt = MutableStateFlow(source.currentMonth() to 0)

        /** The current month, live (ADR 0170). */
        val current: StateFlow<StatsPeriod.Month> =
            readAt.map { it.first }.stateIn(viewModelScope, SharingStarted.Eagerly, readAt.value.first)

        /** Null follows the current month and [THIS_YEAR] the current year; anything else was chosen. */
        private val key = savedState.getStateFlow<String?>(PERIOD_KEY, null)

        val period: StateFlow<StatsPeriod> =
            combine(key, current, ::periodOf)
                .stateIn(viewModelScope, SharingStarted.Eagerly, periodOf(key.value, current.value))

        val periods: StateFlow<Periods> =
            current
                .flatMapLatest(source::observePeriods)
                .stateIn(
                    viewModelScope,
                    WhileSubscribed,
                    current.value.let { Periods(listOf(it), listOf(StatsPeriod.Year(it.value.year))) },
                )

        /** Keeps the last period's numbers until the next one's are in, so nothing flashes. */
        val state: StateFlow<WrappedState> =
            combine(period, readAt) { shown, (month, _) ->
                val running = shown == month || shown == StatsPeriod.Year(month.value.year)
                Triple(shown, running, source.isClosed(shown))
            }.distinctUntilChanged()
                .flatMapLatest { (shown, running, closed) ->
                    source.observeWrapped(shown, resolver).map {
                        WrappedState.Ready(it.data.copy(running = running, closed = closed))
                    }
                }.stateIn(viewModelScope, WhileSubscribed, WrappedState.Loading)

        /** Reads the clock now and at each midnight; runs for as long as the screen is in front. */
        suspend fun keepCurrent() {
            while (true) {
                readAt.update { source.currentMonth() to it.second + 1 }
                delay(source.millisToNextDay())
            }
        }

        private fun periodOf(
            key: String?,
            month: StatsPeriod.Month,
        ): StatsPeriod =
            when (key) {
                null -> month
                THIS_YEAR -> StatsPeriod.Year(month.value.year)
                else -> StatsPeriod.parse(key) ?: month
            }

        fun show(period: StatsPeriod) {
            val month = current.value
            savedState[PERIOD_KEY] =
                when (period) {
                    month -> null
                    StatsPeriod.Year(month.value.year) -> THIS_YEAR
                    else -> period.key
                }
        }

        fun showCurrentMonth() = show(current.value)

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
                        show(StatsStepper.monthOf(shown.value, current.value.value, bars))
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
