package dev.tomasflopes.musicplayer.ui.playlists

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.AppSheet
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.ItemHeader
import dev.tomasflopes.musicplayer.ui.components.PlaylistRow
import dev.tomasflopes.musicplayer.ui.components.SheetHeading
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * The fast add (design 7.12): playlists with the most recently used first, "New playlist" on top, one tap adds
 * [target] and closes the sheet with a one-line message. [onAdded] runs after something was chosen, so a screen can
 * end its selection then and not when the sheet is only swiped away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    target: AddTarget,
    onDismiss: () -> Unit,
    onAdded: () -> Unit = {},
    viewModel: AddToPlaylistViewModel = hiltViewModel(),
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var naming by remember { mutableStateOf(false) }

    // Say what happened while the sheet is still there, then slide it away.
    fun finish(message: String?) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onAdded()
        }
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    val header by produceState<AddHeader?>(null, target) { value = viewModel.header(target) }
    AppSheet(onDismiss, sheetState) {
        SheetHeading("Add to playlist")
        header?.let { AddedHeader(it) }
        HorizontalDivider(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xxs))
        NewRow { naming = true }
        playlists.forEach { item ->
            PlaylistRow(
                item,
                onClick = { scope.launch { finish(viewModel.add(target, item.playlist)) } },
                modifier = Modifier.padding(horizontal = Spacing.xxs),
                artSize = ArtSize.mini,
            )
        }
    }
    if (naming) {
        PlaylistNameDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name ->
                naming = false
                scope.launch { finish(viewModel.createAndAdd(target, name)) }
            },
            onDismiss = { naming = false },
        )
    }
}

@Composable
private fun AddedHeader(header: AddHeader) {
    val leading: (@Composable () -> Unit)? =
        when {
            header.artist != null -> ({ ArtistAvatar(header.artist, header.title, ArtSize.row) })
            header.cover != null -> ({ AlbumArt(header.cover, ArtSize.row) })
            else -> null
        }
    ItemHeader(header.title, header.subtitle, leading)
}

@Composable
private fun NewRow(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(ArtSize.mini)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            "New playlist",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = Spacing.s),
        )
    }
}
