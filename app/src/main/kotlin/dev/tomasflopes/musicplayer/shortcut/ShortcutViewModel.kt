package dev.tomasflopes.musicplayer.shortcut

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Runs a shortcut beyond a rotation of the activity that got it. */
@HiltViewModel
class ShortcutViewModel
    @Inject
    constructor(
        private val runShortcut: RunShortcut,
    ) : ViewModel() {
        fun run(command: ShortcutCommand) {
            viewModelScope.launch { runShortcut(command) }
        }
    }
