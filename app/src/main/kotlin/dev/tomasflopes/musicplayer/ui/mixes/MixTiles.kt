package dev.tomasflopes.musicplayer.ui.mixes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val TileHeight = 60.dp
private val PencilSize = 20.dp

/** One mix on Home: tap to play it, long press or the pencil to edit it. */
@Composable
fun MixTile(
    item: MixItem,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    QuickTileLayout(
        name = item.mix.name,
        onClick = onPlay,
        onLongClick = onEdit,
        longClickLabel = "Edit mix",
        modifier = modifier,
        leading = { AlbumArt(item.cover, TileHeight) },
    ) {
        IconButton(onEdit) {
            Icon(
                Icons.Outlined.Edit,
                contentDescription = "Edit mix",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(PencilSize),
            )
        }
    }
}

/** Rewind stands with the mixes, on its own bone tile; it is a list, so there is nothing to edit. */
@Composable
fun RewindTile(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    QuickTileLayout(
        name = name,
        onClick = onClick,
        modifier = modifier,
        leading = {
            Box(Modifier.size(TileHeight).background(Palette.bone), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.FastRewind, contentDescription = null, tint = Palette.onBone)
            }
        },
    )
}

/** What stands in the row while there is no mix: the way to make one, and what one is. */
@Composable
fun FirstMixTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = Spacing.s).weight(1f)) {
                Text("New mix", style = MaterialTheme.typography.titleMedium)
                Text(
                    "A mix plays songs like the ones you pick for it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickTileLayout(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .heightIn(min = TileHeight)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longClickLabel),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Box(Modifier.width(TileHeight).fillMaxHeight(), contentAlignment = Alignment.Center) { leading() }
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = Spacing.xs),
        )
        trailing()
    }
}
