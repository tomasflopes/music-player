package dev.tomasflopes.musicplayer.debug

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class DebugSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "debug_screen"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Debug screen",
                value = "Folder, scan, playback and listening log",
                onClick = { context.startActivity(Intent(context, DebugActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_000
        }
    }
