package dev.tomasflopes.musicplayer.debug.synctest

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

/** The row in Settings that opens the sync test. It exists only in debug builds (ADR 0019). */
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
            /** After "Write test". */
            const val ORDER = 1_200
        }
    }
