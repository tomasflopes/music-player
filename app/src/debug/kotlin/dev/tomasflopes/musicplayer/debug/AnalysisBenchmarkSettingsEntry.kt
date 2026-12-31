package dev.tomasflopes.musicplayer.debug

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class AnalysisBenchmarkSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "analysis_benchmark"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Analysis benchmark",
                value = "Decode and spectrum timing on 60 songs",
                onClick = { context.startActivity(Intent(context, AnalysisBenchmarkActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_001
        }
    }
