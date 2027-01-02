package dev.tomasflopes.musicplayer.shortcut

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.ui.settings.sync.LibrarySyncRequest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ShortcutViewModel
    @Inject
    constructor(
        private val runShortcut: RunShortcut,
    ) : ViewModel() {
        val librarySync = LibrarySyncRequest()

        fun run(command: ShortcutCommand) {
            when (command) {
                is PlayCommand -> viewModelScope.launch { runShortcut(command) }
                is OpenLibrarySync -> librarySync.ask(command.sync)
            }
        }
    }
