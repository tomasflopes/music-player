package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.MarkedCover
import dev.tomasflopes.musicplayer.ui.components.marked
import dev.tomasflopes.musicplayer.ui.components.playingMark
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val CoverSize = 148.dp
private val PlaySize = 48.dp

/** The newest songs as covers, newest first; a tap plays Recently added from there. Nothing while it is empty. */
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
                JustAddedHeader(added.days, viewModel::shuffleAll)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    itemsIndexed(added.shown, key = { _, song -> song.id.value }) { index, song ->
                        AddedCover(song, onClick = { viewModel.playFrom(index) })
                    }
                }
            }
        }
    }

@Composable
private fun JustAddedHeader(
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
                text = if (days == 1) "Newest first, last day" else "Newest first, last $days days",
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
private fun AddedCover(
    song: Song,
    onClick: () -> Unit,
) {
    val mark = playingMark(song.id)
    Column(Modifier.width(CoverSize).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        MarkedCover(mark, CoverSize) { AlbumArt(song, CoverSize) }
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleMedium.marked(mark),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.xxs),
        )
        Text(
            text = song.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )
    }
}
