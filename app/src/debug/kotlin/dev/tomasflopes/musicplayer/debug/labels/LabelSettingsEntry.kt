package dev.tomasflopes.musicplayer.debug.labels

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class LabelSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "label_songs"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Label songs",
                value = "Rate energy and mood of ${LabelConfig.SONGS} songs",
                onClick = { context.startActivity(Intent(context, LabelActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_010
        }
    }
