package dev.tomasflopes.musicplayer.helper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperCloses
import dev.tomasflopes.musicplayer.core.taste.helper.HelperConfig
import dev.tomasflopes.musicplayer.core.taste.helper.HelperDecision
import dev.tomasflopes.musicplayer.core.taste.helper.LocalDay
import dev.tomasflopes.musicplayer.playback.PlaybackController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject

private const val TICK_MS = 1_000L

/**
 * The "Looking for something else?" card (ADR 0153): one instance for both places it shows in. [choices] is empty
 * while there is no card. It reads the log and never writes to it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LookingForViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val events: PlayEventSource,
        private val closes: HelperCloses,
        private val find: FindHelperChoices,
        private val startChoice: StartHelperChoice,
        private val decision: HelperDecision,
        private val config: HelperConfig,
        private val today: LocalDay,
        private val clock: Clock,
        @HelperDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val shown = MutableStateFlow(emptyList<HelperChoice>())
        val choices: StateFlow<List<HelperChoice>> = shown.asStateFlow()

        private var handledUntilMs = Long.MIN_VALUE

        /** The queue the card was offered in. */
        private var shownEpoch = 0

        init {
            viewModelScope.launch { recentRows().collect(::consider) }
            viewModelScope.launch { playback.state.collect { dropIfQueueChanged(it.epoch, it.current == null) } }
            viewModelScope.launch { dropWhenSettled() }
        }

        fun choose(choice: HelperChoice) {
            hide()
            viewModelScope.launch { startChoice(choice) }
        }

        fun close() {
            hide()
            viewModelScope.launch { closes.addClose(today.epochDay()) }
        }

        /** The last few minutes of the log, asked for again at each song so the window moves along. */
        private fun recentRows(): Flow<List<PlayEvent>> =
            playback.state
                .map { it.current?.id }
                .distinctUntilChanged()
                .flatMapLatest { song ->
                    if (song == null) emptyFlow() else events.observeSince(clock.millis() - config.lookBackMs)
                }.flowOn(dispatcher)

        private suspend fun consider(rows: List<PlayEvent>) {
            val verdict = decision.decide(rows, clock.millis(), handledUntilMs, closes.closesOn(today.epochDay()))
            handledUntilMs = verdict.handledUntilMs
            if (!verdict.show) return
            val playing = playback.state.value
            val found = withContext(dispatcher) { find(playing) }
            // A queue that started while the choices were read has made them stale.
            if (playback.state.value.epoch != playing.epoch) return
            shownEpoch = playing.epoch
            shown.value = found
        }

        private fun dropIfQueueChanged(
            epoch: Int,
            nothingLoaded: Boolean,
        ) {
            if (epoch != shownEpoch || nothingLoaded) hide()
        }

        /** Takes the card away once one song has played long enough while it shows. */
        private suspend fun dropWhenSettled() {
            var song: SongId? = null
            var playedMs = 0L
            shown
                .map { it.isNotEmpty() }
                .distinctUntilChanged()
                .flatMapLatest { visible ->
                    song = null
                    // The null ends the count of a card that is gone.
                    if (!visible) return@flatMapLatest flowOf(null)
                    playback.state.map { it.current?.id to it.isPlaying }.distinctUntilChanged()
                }.collectLatest { now ->
                    val (current, playing) = now ?: return@collectLatest
                    if (current != song) {
                        song = current
                        playedMs = 0
                    }
                    if (!playing) return@collectLatest
                    while (playedMs < config.settledAfterMs) {
                        delay(TICK_MS)
                        playedMs += TICK_MS
                    }
                    hide()
                }
        }

        private fun hide() {
            shown.value = emptyList()
        }
    }
