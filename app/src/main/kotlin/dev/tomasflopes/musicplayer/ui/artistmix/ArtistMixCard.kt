package dev.tomasflopes.musicplayer.ui.artistmix

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.artistimage.initialsOf
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.components.InitialsTile
import dev.tomasflopes.musicplayer.ui.components.RemotePhoto
import dev.tomasflopes.musicplayer.ui.components.rememberArtistImage
import dev.tomasflopes.musicplayer.ui.library.artist.photoModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val PhotoSize = 104.dp
private const val NAME_LINES = 2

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
            .width(PhotoSize)
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = onPlay, onLongClick = onOpenArtist, onLongClickLabel = "Open artist")
            .semantics { contentDescription = "Play ${item.name} and similar" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(PhotoSize).clip(CircleShape).clearAndSetSemantics {}) {
            InitialsTile(
                initialsOf(item.name),
                PhotoSize,
                ground = MaterialTheme.colorScheme.surfaceContainerHigh,
                ink = MaterialTheme.colorScheme.onSurface,
            )
            if (host != null && model != null) RemotePhoto(host, model, Modifier.fillMaxSize())
        }
        Box(Modifier.padding(vertical = Spacing.xxs).clearAndSetSemantics {}) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = NAME_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
