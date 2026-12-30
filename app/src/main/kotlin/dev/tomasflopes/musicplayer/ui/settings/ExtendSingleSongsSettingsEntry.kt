package dev.tomasflopes.musicplayer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

/**
 * "Keep playing when the queue ends" in Settings (ADR 0080, 0116): a song chosen in Search is followed by similar
 * songs, and Discover and shuffled queues get more songs instead of ending. Stored as `extendSingleSongs`.
 */
class ExtendSingleSongsSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "extend-single-songs"
        override val group = SettingsGroup.PLAYBACK
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: ExtendSingleSongsSettingsViewModel = hiltViewModel()
            val enabled by viewModel.enabled.collectAsStateWithLifecycle()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Keep playing when the queue ends", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (enabled) KEEP_GOING else STOP,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = enabled, onCheckedChange = viewModel::onEnabled)
            }
        }

        private companion object {
            /** Right after Crossfade (100), before the debug entries (1_000 and up). */
            const val ORDER = 110
            const val KEEP_GOING = "Search picks, Discover and shuffles keep going"
            const val STOP = "Off: queues stop at their last song"
        }
    }
