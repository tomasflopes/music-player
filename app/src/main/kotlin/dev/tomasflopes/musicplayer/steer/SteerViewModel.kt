package dev.tomasflopes.musicplayer.steer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the steering chips of Now playing talk to (ADR 0147). A tap while one is being applied is ignored. */
@HiltViewModel
class SteerViewModel
    @Inject
    constructor(
        private val steerQueue: SteerQueue,
    ) : ViewModel() {
        private var running: Job? = null

        fun steer(action: SteerAction) {
            if (running?.isActive == true) return
            running = viewModelScope.launch { steerQueue(action) }
        }
    }
