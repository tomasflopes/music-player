package dev.tomasflopes.musicplayer.debug.synctest

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

class SyncTestSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "sync_test"
        override val group = SettingsGroup.DEBUG
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val context = LocalContext.current
            SettingRow(
                title = "Sync test",
                value = "Download, resume and delete in Music/zz-sync-spike",
                onClick = { context.startActivity(Intent(context, SyncTestActivity::class.java)) },
            )
        }

        private companion object {
            const val ORDER = 1_200
        }
    }
