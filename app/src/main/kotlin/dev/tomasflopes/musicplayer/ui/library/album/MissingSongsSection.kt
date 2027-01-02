package dev.tomasflopes.musicplayer.ui.library.album

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack
import dev.tomasflopes.musicplayer.share.ADD_PAGE_NOT_SET
import dev.tomasflopes.musicplayer.share.openInBrowser
import dev.tomasflopes.musicplayer.ui.components.ActionRow
import dev.tomasflopes.musicplayer.ui.components.ActionSheet
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
import dev.tomasflopes.musicplayer.ui.nowplaying.formatPlaybackTime
import dev.tomasflopes.musicplayer.ui.settings.sync.LocalLibrarySyncRequest
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import dev.tomasflopes.musicplayer.ui.theme.tabular
import kotlinx.coroutines.launch

private val TouchSize = 48.dp
private val PlusSize = 20.dp
private const val MS_PER_SEC = 1_000L

internal class MissingSection(
    val rows: List<MissingRow>,
    val albumArtist: String,
    val onShowAll: () -> Unit,
    val onShowHidden: () -> Unit,
    val onAdd: (MissingTrack) -> Unit,
    val onLongPress: (MissingTrack) -> Unit,
)

@Composable
internal fun rememberMissingSection(
    ready: AlbumUiState.Ready,
    viewModel: AlbumViewModel,
): MissingSection {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var pressed by remember { mutableStateOf<MissingTrack?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val librarySync = LocalLibrarySyncRequest.current
    pressed?.let { track -> MissingMenu(track, viewModel) { pressed = null } }
    return MissingSection(
        missingRows(ready.missing, showAll, showHidden),
        ready.album.albumArtist,
        onShowAll = { showAll = true },
        onShowHidden = { showHidden = true },
        onAdd = { track ->
            scope.launch {
                val url = viewModel.addLink(track)
                if (url == null) {
                    Toast.makeText(context, ADD_PAGE_NOT_SET, Toast.LENGTH_LONG).show()
                    librarySync.open = true
                } else {
                    openInBrowser(context, url)
                }
            }
        },
        onLongPress = { pressed = it },
    )
}

internal fun LazyListScope.missingSongs(section: MissingSection) {
    items(section.rows, key = { it.key }, contentType = { it::class }) { row ->
        when (row) {
            is MissingRow.Title -> SectionHeader("Not in your library (${row.count})")
            is MissingRow.Song -> MissingSongRow(row.track, section)
            is MissingRow.ShowAll -> MoreRow("Show all ${row.count}", section.onShowAll)
            is MissingRow.ShowHidden -> MoreRow("Show hidden (${row.count})", section.onShowHidden)
        }
    }
}

@Composable
private fun MissingMenu(
    track: MissingTrack,
    viewModel: AlbumViewModel,
    onDismiss: () -> Unit,
) {
    ActionSheet(onDismiss, header = { SheetTitle(track.title) }) { choose ->
        if (track.hidden) {
            ActionRow(Icons.Default.Visibility, "Bring this song back", true) {
                choose { viewModel.onShowMissing(track) }
            }
        } else {
            ActionRow(Icons.Default.VisibilityOff, "I don't want this song", true) {
                choose { viewModel.onHideMissing(track) }
            }
        }
    }
}

@Composable
private fun MissingSongRow(
    track: MissingTrack,
    section: MissingSection,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val artist = track.artist.takeUnless { it.isBlank() || it.equals(section.albumArtist, ignoreCase = true) }
    val subtitle = listOfNotNull("Hidden".takeIf { track.hidden }, artist).joinToString(" · ")
    val numberWidth = with(LocalDensity.current) { NumberWidth.toDp() }
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = "add",
                onClick = { section.onAdd(track) },
                onLongClickLabel = if (track.hidden) "bring back" else "hide",
                onLongClick = { section.onLongPress(track) },
            ).semantics { contentDescription = "Missing: ${track.title}, add" }
            .padding(horizontal = Spacing.s, vertical = Spacing.xxxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.widthIn(min = numberWidth).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Text(
                text = track.number.toString(),
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = muted,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.weight(1f).padding(start = Spacing.s).clearAndSetSemantics {}) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = formatPlaybackTime(track.durationSec * MS_PER_SEC),
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = muted,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Box(Modifier.size(TouchSize), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(PlusSize), muted)
        }
    }
}

@Composable
private fun MoreRow(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = TouchSize)
            .padding(horizontal = Spacing.s),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
