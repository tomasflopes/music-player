package dev.tomasflopes.musicplayer.ui.lanes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.art.coverTile
import dev.tomasflopes.musicplayer.ui.art.quietOnTint
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val CardWidth = 312.dp
private val CardHeight = 336.dp
private val PlaySize = 56.dp
private val PlayIcon = 32.dp
private val InitialsSize = 160.dp
private const val INITIALS_ALPHA = 0.25f
private const val FADE_FROM = 0.4f
private const val FADE_TO = 0.8f
private const val NAME_LINES = 2
private const val ARTIST_LINES = 2

/** One lane on Home: the whole card plays it, and TalkBack reads it as one item. */
@Composable
fun LaneCard(
    item: LaneItem,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cover = item.cover
    val tint = if (cover != null) rememberCoverTint(cover) else coverTile(item.name).color
    Surface(
        onClick = onPlay,
        modifier =
            modifier
                .width(CardWidth)
                .height(CardHeight)
                .semantics { contentDescription = "Play ${item.name}, ${item.artists}" },
        shape = MaterialTheme.shapes.extraLarge,
        color = tint,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(Modifier.clearAndSetSemantics {}) {
            if (cover != null) {
                AlbumArt(cover, CardWidth)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(FADE_FROM to Color.Transparent, FADE_TO to tint)),
                )
            } else {
                BigInitials(coverTile(item.name).initials, Modifier.align(Alignment.TopEnd).padding(Spacing.m))
            }
            CardText(item, Modifier.align(Alignment.BottomStart))
        }
    }
}

/** Stands in for the cover when no seed has one. */
@Composable
private fun BigInitials(
    initials: String,
    modifier: Modifier = Modifier,
) {
    val size = with(LocalDensity.current) { InitialsSize.toSp() }
    Text(
        text = initials,
        style = MaterialTheme.typography.displayLarge,
        fontSize = size,
        lineHeight = size,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = INITIALS_ALPHA),
        modifier = modifier,
    )
}

@Composable
private fun CardText(
    item: LaneItem,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(Spacing.m), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f).padding(end = Spacing.xs)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineLarge,
                maxLines = NAME_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.artists,
                style = MaterialTheme.typography.bodyMedium,
                color = quietOnTint(),
                maxLines = ARTIST_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.xxs),
            )
        }
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
            Box(Modifier.size(PlaySize), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(PlayIcon))
            }
        }
    }
}
