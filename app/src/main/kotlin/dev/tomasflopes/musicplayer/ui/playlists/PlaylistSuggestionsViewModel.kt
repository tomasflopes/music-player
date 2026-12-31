package dev.tomasflopes.musicplayer.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.playlists.AddSongsToPlaylist
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistDismissals
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.core.taste.suggest.PlaylistSuggestions
import dev.tomasflopes.musicplayer.core.taste.suggest.SuggestionPlace
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlaylistSuggestionsViewModel
    @Inject
    constructor(
        private val suggestions: PlaylistSuggestions,
        private val addSongs: AddSongsToPlaylist,
        private val dismissals: PlaylistDismissals,
        private val clock: Clock,
    ) : ViewModel() {
        private data class Target(
            val id: PlaylistId,
            val place: SuggestionPlace,
        )

        private val target = MutableStateFlow<Target?>(null)

        val songs: StateFlow<List<Song>> =
            target
                .flatMapLatest { shown ->
                    if (shown == null) flowOf(emptyList()) else suggestions.observe(shown.id, shown.place)
                }.stateIn(viewModelScope, WhileSubscribed, emptyList())

        fun open(
            id: PlaylistId,
            place: SuggestionPlace,
        ) {
            target.value = Target(id, place)
        }

        fun onAdd(song: Song) {
            val shown = target.value ?: return
            viewModelScope.launch { addSongs(shown.id, listOf(song.id)) }
        }

        fun onDismiss(song: Song) {
            val shown = target.value ?: return
            viewModelScope.launch { dismissals.dismiss(shown.id, song.id, clock.millis()) }
        }
    }
