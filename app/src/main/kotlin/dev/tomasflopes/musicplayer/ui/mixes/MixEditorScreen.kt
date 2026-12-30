package dev.tomasflopes.musicplayer.ui.mixes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.mixes.MixLimits
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.ui.components.ArtistRow
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.PickBox
import dev.tomasflopes.musicplayer.ui.components.SearchField
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.components.pickedBackground
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Create ([mixId] null) or edit a mix with seeds picked from songs and artists. */
@Composable
fun MixEditorScreen(
    mixId: Long?,
    onBack: () -> Unit,
    viewModel: MixEditorViewModel = hiltViewModel(),
) {
    LaunchedEffect(mixId) { viewModel.open(mixId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    val picked = state.seeds.map { it.seed }.toSet()
    Column(Modifier.fillMaxSize().imePadding()) {
        MixEditorContent(state, picked, viewModel, onBack, scope) { confirmingDelete = true }
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Delete this mix?") },
            text = { Text("The mix goes away. Your listening history keeps its plays.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        scope.launch {
                            viewModel.delete()
                            onBack()
                        }
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ColumnScope.MixEditorContent(
    state: MixEditorState,
    picked: Set<MixSeed>,
    viewModel: MixEditorViewModel,
    onBack: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
    onDelete: () -> Unit,
) {
    BackTitleRow(onBack, title = if (state.isNew) "New mix" else "Edit mix")
    MixForm(state, picked, viewModel)
    state.message?.let { message ->
        Text(
            message,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (!state.isNew) {
            Button(
                onClick = onDelete,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                modifier = Modifier.heightIn(min = ButtonHeight),
            ) { Text("Delete") }
        }
        Button(
            onClick = { scope.launch { if (viewModel.save()) onBack() } },
            modifier = Modifier.weight(1f).heightIn(min = ButtonHeight),
        ) {
            Text(if (state.isNew) "Create mix" else "Save")
        }
    }
}

private val ButtonHeight = 52.dp

/** Where the search field sits in the list: after the name, the count and the picked seeds. */
private const val SEARCH_ITEM = 3

/**
 * Everything above the buttons scrolls as one list, so five seeds, large text or the keyboard never push the search
 * field or the buttons out of reach. Typing brings the field to the top, with its matches under it.
 */
@Composable
private fun ColumnScope.MixForm(
    state: MixEditorState,
    picked: Set<MixSeed>,
    viewModel: MixEditorViewModel,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.query) {
        if (state.query.isNotEmpty()) listState.animateScrollToItem(SEARCH_ITEM)
    }
    LazyColumn(Modifier.weight(1f), state = listState) {
        item(key = "name") {
            TextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = { Text("Name") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                shape = MaterialTheme.shapes.large,
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s),
            )
        }
        item(key = "count") { SeedCount(state) }
        item(key = "seeds") { SelectedSeeds(state, viewModel) }
        item(key = "search") {
            SearchField(state.query, viewModel::onQueryChange, placeholder = "Search songs and artists to add")
        }
        searchResults(state, picked, viewModel)
    }
}

/** How many songs and artists are picked, and the least to pick while there are fewer. */
@Composable
private fun SeedCount(state: MixEditorState) {
    Column(Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xxs)) {
        Text(
            "Songs and artists: ${state.seeds.size} of ${MixLimits.MAX_SEEDS}",
            style = MaterialTheme.typography.labelLarge,
        )
        if (state.needsMore) {
            Text(
                "Pick at least ${MixLimits.CREATE_MIN_SEEDS}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The picked seeds as removable chips, wrapped onto as many rows as they need. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SelectedSeeds(
    state: MixEditorState,
    viewModel: MixEditorViewModel,
) {
    if (state.seeds.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        modifier = Modifier.padding(start = Spacing.s, end = Spacing.s, bottom = Spacing.xs),
    ) {
        state.seeds.forEach { item ->
            InputChip(
                selected = true,
                onClick = { viewModel.toggle(item.seed) },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                shape = CircleShape,
                border = null,
                colors =
                    InputChipDefaults.inputChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                modifier = Modifier.heightIn(min = Spacing.xxl),
                trailingIcon = {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Remove ${item.label}",
                        modifier = Modifier.size(InputChipDefaults.IconSize),
                    )
                },
            )
        }
    }
}

private fun LazyListScope.searchResults(
    state: MixEditorState,
    picked: Set<MixSeed>,
    viewModel: MixEditorViewModel,
) {
    items(state.artists, key = { "artist-${it.id.value}" }) { artist ->
        val seed = MixSeed(MixSeedKind.ARTIST, artist.id.value)
        PickableArtistRow(artist, seed in picked) { viewModel.toggle(seed) }
    }
    items(state.songs, key = { "song-${it.id.value}" }) { song ->
        val seed = MixSeed(MixSeedKind.SONG, song.id.value)
        SongRow(
            showsPlaying = false,
            song = song,
            onClick = { viewModel.toggle(seed) },
            modifier = Modifier.pickedBackground(seed in picked),
            trailing = { PickBox(seed in picked, onCheckedChange = { viewModel.toggle(seed) }) },
        )
    }
}

/** An artist among the matches: a tap on the row or on its mark picks or unpicks them. */
@Composable
internal fun PickableArtistRow(
    artist: Artist,
    picked: Boolean,
    onToggle: () -> Unit,
) {
    ArtistRow(
        artist = artist,
        onClick = onToggle,
        modifier = Modifier.pickedBackground(picked),
        trailing = { PickBox(picked, onCheckedChange = { onToggle() }) },
    )
}
