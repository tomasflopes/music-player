package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.playFrom
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class JustAdded(
    val songs: List<Song>,
    val days: Int,
) {
    val shown: List<Song> get() = songs.take(SHOWN)

    private companion object {
        const val SHOWN = 3
    }
}

@HiltViewModel
class JustAddedViewModel
    @Inject
    constructor(
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
        settings: SettingsRepository,
        private val playback: PlaybackController,
        private val clock: Clock,
    ) : ViewModel() {
        private val list = providers.firstOrNull { it.id == RecentlyAddedProvider.ID }

        val state: StateFlow<JustAdded?> =
            combine(list?.songs() ?: flowOf(emptyList()), settings.recentlyAddedDays, ::JustAdded)
                .stateIn(viewModelScope, WhileSubscribed, null)

        fun ageOf(song: Song): String {
            val added = LocalDate.ofInstant(Instant.ofEpochSecond(song.dateAddedEpochSec), ZoneId.systemDefault())
            val days = ChronoUnit.DAYS.between(added, LocalDate.ofInstant(clock.instant(), ZoneId.systemDefault()))
            return when {
                days <= 0 -> "Today"
                days == 1L -> "Yesterday"
                else -> "$days days"
            }
        }

        fun playFrom(index: Int) = play(index, shuffle = false, picked = true)

        fun shuffleAll() = play(0, shuffle = true, picked = false)

        private fun play(
            index: Int,
            shuffle: Boolean,
            picked: Boolean,
        ) {
            val source = list?.playSource ?: return
            playback.playFrom(state.value?.songs.orEmpty(), index, shuffle, source, picked)
        }
    }
