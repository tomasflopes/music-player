package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The Recently added list as Home shows it: the newest [shown], and the window in days it covers. */
data class JustAdded(
    val songs: List<Song>,
    val days: Int,
) {
    val shown: List<Song> get() = songs.take(SHOWN)

    private companion object {
        const val SHOWN = 20
    }
}

@HiltViewModel
class JustAddedViewModel
    @Inject
    constructor(
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
        settings: SettingsRepository,
        private val playback: PlaybackController,
    ) : ViewModel() {
        private val list = providers.firstOrNull { it.id == RecentlyAddedProvider.ID }

        /** `null` while loading. */
        val state: StateFlow<JustAdded?> =
            combine(list?.songs() ?: flowOf(emptyList()), settings.recentlyAddedDays, ::JustAdded)
                .stateIn(viewModelScope, WhileSubscribed, null)

        /** A tapped cover: the whole list from that song, as from the list's own screen. */
        fun playFrom(index: Int) = play(index, shuffle = false, picked = true)

        fun shuffleAll() = play(0, shuffle = true, picked = false)

        private fun play(
            index: Int,
            shuffle: Boolean,
            picked: Boolean,
        ) {
            val songs = state.value?.songs.orEmpty()
            val source = list?.playSource ?: return
            if (index !in songs.indices) return
            playback.play(PlayRequest(songs.map { it.ref }, index, shuffle, source, picked))
        }
    }
