package dev.tomasflopes.musicplayer.ui.settings.review

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.ActionRow
import dev.tomasflopes.musicplayer.ui.components.ActionSheet
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.AppDialog
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.GroupName
import dev.tomasflopes.musicplayer.ui.components.MarkedCover
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
import dev.tomasflopes.musicplayer.ui.components.SongHeader
import dev.tomasflopes.musicplayer.ui.components.marked
import dev.tomasflopes.musicplayer.ui.components.playingMark
import dev.tomasflopes.musicplayer.ui.selection.SelectionState
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private const val INTRO = "These songs aren't on the server. They keep playing until you decide."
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
        AppDialog(
            onDismiss = viewModel::dismiss,
            confirmLabel = dialog.button,
            onConfirm = {
                selection.clear()
                viewModel.confirm()
            },
            title = dialog.title,
            text = dialog.text,
            destructive = dialog.delete,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionRow(
    ui: ReviewUiState,
    selection: SelectionState<String>,
    viewModel: ReviewViewModel,
) {
    BackHandler { selection.clear() }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = Spacing.xxs),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = selection::clear) { Icon(Icons.Default.Close, contentDescription = "Clear selection") }
            Text("${selection.count} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SelectionButton(Icons.Default.Check, "Keep", ui.canAct) {
                viewModel.keep(selection.selected)
                selection.clear()
            }
            SelectionButton(Icons.Default.Delete, "Delete", ui.canDelete) { viewModel.askDelete(selection.selected) }
        }
    }
}

@Composable
private fun SelectionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = null)
        Text(label, modifier = Modifier.padding(start = Spacing.xxs))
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
            ) { choose ->
                ActionRow(Icons.Default.Check, "Keep", ui.canAct) { choose { viewModel.keep(listOf(row.path)) } }
                ActionRow(Icons.Default.Delete, "Delete", ui.canDelete) {
                    choose { viewModel.askDelete(listOf(row.path)) }
                }
            }
        }
        if (ui.kept.isNotEmpty()) item { Heading("Kept") }
        itemsIndexed(ui.kept, key = { _, row -> row.path }) { index, row ->
            ReviewSongRow(row, modifier = Modifier.cardRow(index, ui.kept.size), selected = false, onClick = {
                viewModel.play(row.path)
            }) { choose ->
                ActionRow(Icons.AutoMirrored.Filled.Undo, "Review again", ui.canAct) {
                    choose { viewModel.reviewAgain(row.path) }
                }
            }
        }
    }
}

/** The second line is the path: a song renamed on the server has the same title twice. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReviewSongRow(
    row: ReviewRow,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    menu: @Composable (choose: (() -> Unit) -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val mark = row.song?.let { playingMark(it.id) }
    val tint = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_ALPHA) else Color.Transparent
    Row(
        modifier
            .fillMaxWidth()
            .background(tint)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MarkedCover(mark, ArtSize.row) { AlbumArt(row.song, ArtSize.row) }
        Column(Modifier.weight(1f).padding(start = Spacing.s)) {
            Text(
                row.title,
                style = MaterialTheme.typography.titleMedium.marked(mark),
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
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Song actions")
        }
    }
    if (open) {
        ActionSheet({ open = false }, header = { RowHeader(row) }) { choose -> menu(choose) }
    }
}

@Composable
private fun RowHeader(row: ReviewRow) {
    val song = row.song
    if (song != null) SongHeader(song) else SheetTitle(row.title)
}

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
