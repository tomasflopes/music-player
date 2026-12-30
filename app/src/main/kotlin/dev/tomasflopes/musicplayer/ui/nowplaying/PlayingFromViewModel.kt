package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistReader
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The names that are not on the queue's entry itself; `null` when one is not at hand. */
internal data class SourceNames(
    val mix: String? = null,
    val lane: String? = null,
    val playlist: String? = null,
)

/** Looks up the name of what the playing queue came from. */
@HiltViewModel
class PlayingFromViewModel
    @Inject
    constructor(
        playback: PlaybackController,
        mixes: MixReader,
        playlists: PlaylistReader,
        lanes: LaneConfig,
    ) : ViewModel() {
        val name: StateFlow<String> =
            combine(
                playback.state,
                mixes.observeMixes(),
                playlists.observePlaylists(),
            ) { state, mixList, playlistList ->
                val names =
                    SourceNames(
                        mix = mixList.firstOrNull { it.id.value == state.mixId }?.name,
                        lane = lanes.lanes.firstOrNull { it.id == state.laneId }?.name,
                        playlist = playlistList.firstOrNull { it.id.value == state.playlistId }?.name,
                    )
                playingFrom(state.source, state.current, names)
            }.stateIn(viewModelScope, WhileSubscribed, "")
    }
