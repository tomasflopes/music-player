package dev.tomasflopes.musicplayer.ui.settings.sync

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.tomasflopes.musicplayer.share.openInBrowser
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private const val PAGE_ERROR = "Enter an address like https://example.com, without a path"

@Composable
internal fun AddMusicSettings(
    page: String?,
    onSave: (String) -> Boolean,
) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    SettingRow("Add music page", page ?: "Not set", { open = true })
    if (page != null) {
        TextButton(
            onClick = { openInBrowser(context, page) },
            modifier = Modifier.padding(horizontal = Spacing.xs),
        ) { Text("Open") }
    }
    if (open) {
        AddressDialog("Add music page", "https://example.com", PAGE_ERROR, page.orEmpty(), onSave) { open = false }
    }
}
