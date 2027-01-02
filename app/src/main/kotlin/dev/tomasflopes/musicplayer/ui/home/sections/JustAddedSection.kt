package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.components.songCountLabel
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListRoute
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val PlaySize = 48.dp

class JustAddedSection
    @Inject
    constructor() : HomeSection {
        override val id = "just_added"
        override val order = 25

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: JustAddedViewModel = hiltViewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            val added = state?.takeIf { it.songs.isNotEmpty() } ?: return
            Column {
                JustAddedHeader(added.songs.size, added.days, viewModel::shuffleAll)
                added.shown.forEachIndexed { index, song ->
                    AddedRow(song, viewModel.ageOf(song), onClick = { viewModel.playFrom(index) })
                }
                TextButton(
                    onClick = { onNavigate(DynamicListRoute.create(RecentlyAddedProvider.ID)) },
                    modifier = Modifier.padding(horizontal = Spacing.xxs),
                ) {
                    Text("Show all")
                }
            }
        }
    }

@Composable
private fun JustAddedHeader(
    songs: Int,
    days: Int,
    onShuffle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.s, end = Spacing.s, top = Spacing.l, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Just added", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "${songCountLabel(songs)} in ${if (days == 1) "1 day" else "$days days"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledIconButton(
            onClick = onShuffle,
            modifier = Modifier.size(PlaySize),
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
        ) {
            Icon(Icons.Default.Shuffle, contentDescription = "Shuffle recently added")
        }
    }
}

@Composable
private fun AddedRow(
    song: Song,
    age: String,
    onClick: () -> Unit,
) {
    SongRow(
        song = song,
        onClick = onClick,
        subtitle = song.artistName,
        verticalPadding = Spacing.xxxs,
        trailing = {
            Text(
                age,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.xs),
            )
        },
    )
}
