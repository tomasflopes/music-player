package dev.tomasflopes.musicplayer.ui.settings.sync

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

@Stable
class LibrarySyncRequest {
    var open by mutableStateOf(false)
    var sync by mutableStateOf(false)

    fun ask(sync: Boolean) {
        open = true
        this.sync = sync
    }
}

val LocalLibrarySyncRequest = staticCompositionLocalOf { LibrarySyncRequest() }
