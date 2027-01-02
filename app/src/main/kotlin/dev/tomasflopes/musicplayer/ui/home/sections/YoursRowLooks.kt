package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.songCountLabel
import dev.tomasflopes.musicplayer.ui.mixes.MixItem
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistItem
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing

@Composable
internal fun ListRow(
    row: YoursRow.OfList,
    onClick: () -> Unit,
) {
    TwoLineRow(
        name = row.card.title,
        line =
            row.card.songCount
                ?.let(::songCountLabel)
                .orEmpty(),
        onClick = onClick,
        leading = { row.look.Leading() },
    )
}

@Composable
fun MixRow(
    item: MixItem,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
) {
    TwoLineRow(
        name = item.mix.name,
        line = "Mix",
        onClick = onPlay,
        onLongClick = onEdit,
        longClickLabel = "Edit mix",
        leading = {
            Box(
                Modifier
                    .size(ArtSize.row)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
    )
}

@Composable
internal fun PlaylistItemRow(
    item: PlaylistItem,
    onClick: () -> Unit,
) {
    TwoLineRow(
        name = item.playlist.name,
        line = "Playlist, ${songCountLabel(item.playlist.songCount)}",
        onClick = onClick,
        leading = { AlbumArt(item.cover, ArtSize.row) },
    )
}

@Composable
private fun TwoLineRow(
    name: String,
    line: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longClickLabel)
                .padding(horizontal = Spacing.s, vertical = Spacing.xxxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f).padding(start = Spacing.s)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
