package dev.tomasflopes.musicplayer.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.playlists.AddSongsToPlaylist
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistDismissals
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.suggest.PlaylistSuggestions
import dev.tomasflopes.musicplayer.core.taste.suggest.SuggestionPlace
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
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
        private val playback: PlaybackController,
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

        fun onPlay(song: Song) {
            val from = songs.value.dropWhile { it.id != song.id }
            if (from.isEmpty()) return
            playback.play(PlayRequest(from.map { it.ref }, 0, shuffle = false, PlaySource.SONGS, picked = true))
        }

        fun onPlayNext(song: Song) = playback.playNext(listOf(song.ref))

        fun onAddToQueue(song: Song) = playback.addToQueue(listOf(song.ref))

        fun onAdd(song: Song) {
            val shown = target.value ?: return
            viewModelScope.launch { addSongs(shown.id, listOf(song.id)) }
        }

        fun onDismiss(song: Song) {
            val shown = target.value ?: return
            viewModelScope.launch { dismissals.dismiss(shown.id, song.id, clock.millis()) }
        }
    }
