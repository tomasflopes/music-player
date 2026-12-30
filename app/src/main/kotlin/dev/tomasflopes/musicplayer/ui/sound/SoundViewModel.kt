package dev.tomasflopes.musicplayer.ui.sound

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfileSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The details of one song; [details] is null while they are being read. */
data class SoundState(
    val songId: SongId? = null,
    val details: SoundDetails? = null,
)

/** Reads only: nothing is written or logged, and the queue is not involved. */
@HiltViewModel
class SoundViewModel
    @Inject
    constructor(
        private val rankings: SoundRankings,
        private val profiles: TransitionProfileSource,
    ) : ViewModel() {
        private val describer = SoundDescriber()
        private val mutableState = MutableStateFlow(SoundState())
        private var reading: Job? = null

        val state: StateFlow<SoundState> = mutableState.asStateFlow()

        /** Reads [songId] again on every call, so a song analysed since the last one shows up. */
        fun show(songId: SongId) {
            reading?.cancel()
            mutableState.value = SoundState(songId)
            reading =
                viewModelScope.launch {
                    val standing = rankings.standing(songId.value)
                    val profile = standing?.let { profiles.profile(songId.value) }
                    mutableState.value = SoundState(songId, describer.describe(standing, profile))
                }
        }
    }
