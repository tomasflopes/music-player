package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class WriteSpikeSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "write_spike"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Write test",
                value = "Add, replace and delete in Music/zz-sync-spike",
                onClick = { context.startActivity(Intent(context, WriteSpikeActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_100
        }
    }
