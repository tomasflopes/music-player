package dev.tomasflopes.musicplayer.ui.home.dynamiclist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DynamicListViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
        private val settings: SettingsRepository,
    ) : ViewModel() {
        private val providersById = providers.associateBy { it.id }
        private val listId = MutableStateFlow<String?>(null)

        val state: StateFlow<DynamicListUiState> =
            listId
                .flatMapLatest { id -> render(id) }
                .stateIn(viewModelScope, WhileSubscribed, DynamicListUiState.Loading)

        fun open(id: String) {
            listId.value = id
        }

        fun hold(id: String): AutoCloseable = providersById[id]?.hold() ?: AutoCloseable {}

        fun onShuffle() = start(startIndex = 0, shuffle = true, picked = false)

        fun onSongClick(index: Int) = start(startIndex = index, shuffle = false, picked = true)

        fun onPlayNext(song: Song) = playback.playNext(listOf(song.ref))

        fun onAddToQueue(song: Song) = playback.addToQueue(listOf(song.ref))

        fun onPlayNextSelected(ids: List<SongId>) = tickedRefs(ids).ifNotEmpty(playback::playNext)

        fun onAddToQueueSelected(ids: List<SongId>) = tickedRefs(ids).ifNotEmpty(playback::addToQueue)

        private fun List<SongRef>.ifNotEmpty(action: (List<SongRef>) -> Unit) {
            if (isNotEmpty()) action(this)
        }

        private fun tickedRefs(ids: List<SongId>): List<SongRef> {
            val wanted = ids.toSet()
            val shown = (state.value as? DynamicListUiState.Ready)?.songs.orEmpty()
            return shown.filter { it.id in wanted }.map { it.ref }
        }

        private fun start(
            startIndex: Int,
            shuffle: Boolean,
            picked: Boolean,
        ) {
            val ready = state.value as? DynamicListUiState.Ready ?: return
            if (startIndex !in ready.songs.indices) return
            playback.play(PlayRequest(ready.songs.map { it.ref }, startIndex, shuffle, ready.playSource, picked))
        }

        private fun render(id: String?): Flow<DynamicListUiState> {
            val provider = id?.let(providersById::get)
            return when {
                id == null -> flowOf(DynamicListUiState.Loading)
                provider == null -> flowOf(DynamicListUiState.NotFound)
                else -> ready(provider)
            }
        }

        private fun ready(provider: DynamicListProvider): Flow<DynamicListUiState> =
            combine(provider.songs(), windowDays(provider)) { songs, days ->
                DynamicListUiState.Ready(provider.title, songs, provider.playSource, days, provider.showsPlaces)
            }

        private fun windowDays(provider: DynamicListProvider): Flow<Int?> =
            if (provider.id == RecentlyAddedProvider.ID) settings.recentlyAddedDays else flowOf(null)
    }
