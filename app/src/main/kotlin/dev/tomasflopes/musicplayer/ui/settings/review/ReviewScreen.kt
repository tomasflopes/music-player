package dev.tomasflopes.musicplayer.ui.settings.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.GroupName
import dev.tomasflopes.musicplayer.ui.selection.SelectionState
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private const val INTRO = "These songs aren't on the mini. They keep playing until you decide."
private const val SELECTED_ALPHA = 0.18f
private val CardCorner = 18.dp

/** Songs that are only on this phone (ADR 0138): keep, delete, or undo a keep. */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selection = remember { SelectionState<String>() }
    LifecycleResumeEffect(viewModel) {
        viewModel.checkAccess()
        onPauseOrDispose {}
    }
    Column(Modifier.fillMaxSize()) {
        BackTitleRow(onBack, title = "Only on this phone")
        val ui = state ?: return@Column
        if (selection.active) SelectionRow(ui, selection, viewModel)
        if (ui.deleting) LinearProgressIndicator(Modifier.fillMaxWidth())
        ui.reason?.let { Line(it) }
        ui.notice?.let { Line(it) }
        if (ui.pending.isEmpty() && ui.kept.isEmpty()) {
            EmptyState("Nothing to review.")
        } else {
            ReviewList(ui, selection, viewModel)
        }
    }
    state?.dialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = dialog.title?.let { { Text(it) } },
            text = { Text(dialog.text) },
            confirmButton = {
                TextButton(onClick = {
                    selection.clear()
                    viewModel.confirm()
                }) { Text(dialog.button) }
            },
            dismissButton = { TextButton(onClick = viewModel::dismiss) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SelectionRow(
    ui: ReviewUiState,
    selection: SelectionState<String>,
    viewModel: ReviewViewModel,
) {
    BackHandler { selection.clear() }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = selection::clear) { Icon(Icons.Default.Close, contentDescription = "Clear selection") }
        Text("${selection.count} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(
            onClick = {
                viewModel.keep(selection.selected)
                selection.clear()
            },
            enabled = ui.canAct,
        ) { Text("Keep") }
        TextButton(onClick = { viewModel.askDelete(selection.selected) }, enabled = ui.canDelete) { Text("Delete") }
    }
}

@Composable
private fun ReviewList(
    ui: ReviewUiState,
    selection: SelectionState<String>,
    viewModel: ReviewViewModel,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { Line(INTRO) }
        if (ui.pending.isNotEmpty()) {
            item {
                Heading("To review") {
                    TextButton(onClick = viewModel::askKeepAll, enabled = ui.canAct) { Text("Keep all") }
                }
            }
        }
        itemsIndexed(ui.pending, key = { _, row -> row.path }) { index, row ->
            ReviewSongRow(
                row,
                modifier = Modifier.cardRow(index, ui.pending.size),
                selected = selection.isSelected(row.path),
                onClick = { selection.onTap(row.path) { viewModel.play(row.path) } },
                onLongClick = { selection.onLongPress(row.path) },
            ) { close ->
                MenuItem("Keep", ui.canAct) {
                    close()
                    viewModel.keep(listOf(row.path))
                }
                MenuItem("Delete", ui.canDelete) {
                    close()
                    viewModel.askDelete(listOf(row.path))
                }
            }
        }
        if (ui.kept.isNotEmpty()) item { Heading("Kept") }
        itemsIndexed(ui.kept, key = { _, row -> row.path }) { index, row ->
            ReviewSongRow(row, modifier = Modifier.cardRow(index, ui.kept.size), selected = false, onClick = {
                viewModel.play(row.path)
            }) { close ->
                MenuItem("Review again", ui.canAct) {
                    close()
                    viewModel.reviewAgain(row.path)
                }
            }
        }
    }
}

/** The second line is the path: a song renamed on the mini has the same title twice. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReviewSongRow(
    row: ReviewRow,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val tint = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_ALPHA) else Color.Transparent
    Row(
        modifier
            .fillMaxWidth()
            .background(tint)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(row.song, ArtSize.row)
        Column(Modifier.weight(1f).padding(start = Spacing.s)) {
            Text(
                row.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                row.path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Song actions")
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
        }
    }
}

@Composable
private fun MenuItem(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) = DropdownMenuItem(text = { Text(label) }, onClick = onClick, enabled = enabled)

@Composable
private fun Heading(
    text: String,
    trailing: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        GroupName(text, Modifier.weight(1f))
        trailing()
    }
}

/** This row's part of its group's card: the list stays lazy, so the card is drawn row by row. */
@Composable
private fun Modifier.cardRow(
    index: Int,
    count: Int,
): Modifier {
    val top = if (index == 0) CardCorner else 0.dp
    val bottom = if (index == count - 1) CardCorner else 0.dp
    return padding(horizontal = Spacing.s)
        .clip(RoundedCornerShape(top, top, bottom, bottom))
        .background(MaterialTheme.colorScheme.surfaceContainer)
}

@Composable
private fun Line(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
