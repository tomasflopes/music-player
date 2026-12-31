package dev.tomasflopes.musicplayer.debug

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class ConsistencyReportSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "consistency_report"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Consistency report",
                value = "Re-analyse 20 imported songs, largest gap per feature",
                onClick = { context.startActivity(Intent(context, ConsistencyReportActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_002
        }
    }
