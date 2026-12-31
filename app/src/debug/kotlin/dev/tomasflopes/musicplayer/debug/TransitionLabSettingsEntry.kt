package dev.tomasflopes.musicplayer.debug

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class TransitionLabSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "transition_lab"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Transition lab",
                value = "Plan, play and measure a DJ transition between two songs",
                onClick = { context.startActivity(Intent(context, TransitionLabActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_004
        }
    }
