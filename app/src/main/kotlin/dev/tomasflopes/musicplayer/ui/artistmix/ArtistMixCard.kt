package dev.tomasflopes.musicplayer.ui.artistmix

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.artistimage.initialsOf
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.components.InitialsTile
import dev.tomasflopes.musicplayer.ui.components.RemotePhoto
import dev.tomasflopes.musicplayer.ui.components.rememberArtistImage
import dev.tomasflopes.musicplayer.ui.library.artist.photoModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val CardWidth = 156.dp

@Composable
fun ArtistMixCard(
    item: ArtistMixItem,
    onPlay: () -> Unit,
    onOpenArtist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = LocalArtistImageHost.current
    val model = photoModel(host, rememberArtistImage(host, item.artistId, item.name))
    Column(
        modifier
            .width(CardWidth)
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = onPlay, onLongClick = onOpenArtist, onLongClickLabel = "Open artist")
            .semantics { contentDescription = "Play ${item.name} and similar" },
    ) {
        Box(Modifier.size(CardWidth).clip(MaterialTheme.shapes.large)) {
            Box(Modifier.clearAndSetSemantics {}) { InitialsTile(initialsOf(item.name), CardWidth) }
            if (host != null && model != null) RemotePhoto(host, model, Modifier.fillMaxSize())
        }
        Column(Modifier.padding(vertical = Spacing.xxs, horizontal = Spacing.xxxs).clearAndSetSemantics {}) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "and similar",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
