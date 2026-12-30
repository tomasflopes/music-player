package dev.tomasflopes.musicplayer.ui.playlists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistName
import dev.tomasflopes.musicplayer.ui.components.AppDialog
import dev.tomasflopes.musicplayer.ui.components.AppTextField

/** Asks for a playlist name: new ([initial] empty) or a rename. The button stays off until the name is valid. */
@Composable
fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initial: String = "",
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppDialog(
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        onConfirm = { onConfirm(text) },
        title = title,
        enabled = PlaylistName.clean(text) != null,
    ) {
        AppTextField(
            value = text,
            onValueChange = { text = it.take(PlaylistName.MAX_LENGTH) },
            placeholder = "Playlist name",
            modifier = Modifier.focusRequester(focus),
        )
    }
}
