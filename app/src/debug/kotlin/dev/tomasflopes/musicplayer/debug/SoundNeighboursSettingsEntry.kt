package dev.tomasflopes.musicplayer.debug

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class SoundNeighboursSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "sound_neighbours"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Sound neighbours",
                value = "Pick a song, see the 20 that sound closest",
                onClick = { context.startActivity(Intent(context, SoundNeighboursActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_003
        }
    }
