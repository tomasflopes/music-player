package dev.tomasflopes.musicplayer.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.ui.components.ActionHeight
import dev.tomasflopes.musicplayer.ui.components.AppSheet
import dev.tomasflopes.musicplayer.ui.components.SheetHeading
import dev.tomasflopes.musicplayer.ui.theme.Spacing

internal fun onlineModeLabel(mode: OnlineMode): String =
    when (mode) {
        OnlineMode.OFF -> "Off"
        OnlineMode.WIFI_ONLY -> "Wi-Fi only"
        OnlineMode.ALWAYS -> "Always"
    }

@Composable
fun OnlineModeSheet(
    title: String,
    explanation: String,
    selected: OnlineMode,
    onSelect: (OnlineMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(onDismiss) {
        SheetHeading(title, explanation)
        Column(Modifier.selectableGroup()) {
            OnlineMode.entries.forEach { mode ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = mode == selected, role = Role.RadioButton) {
                                onSelect(mode)
                                onDismiss()
                            }.heightIn(min = ActionHeight)
                            .padding(horizontal = Spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        onlineModeLabel(mode),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (mode == selected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
