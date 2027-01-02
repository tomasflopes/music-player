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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tomasflopes.musicplayer.ui.components.MixArt
import dev.tomasflopes.musicplayer.ui.components.WholeWordsText
import dev.tomasflopes.musicplayer.ui.components.mixColours
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val CardWidth = 200.dp
private val CardHeight = 252.dp
private val ArtHeight = 212.dp
private val PlaySize = 36.dp
private const val FADE_FROM = 0.45f
private const val FADE_TO = 0.82f
private const val NAME_LINES = 2
private const val ARTIST_LINES = 3
private const val SCRIM_SOLID_FROM = 0.24f
private const val SCRIM_ALPHA = 0.85f

@Composable
fun LaneCard(
    item: LaneItem,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colours = mixColours(item.day.laneId)
    Surface(
        onClick = onPlay,
        modifier =
            modifier
                .width(CardWidth)
                .height(CardHeight)
                .semantics { contentDescription = "Play ${item.name}, ${item.artists}" },
        shape = MaterialTheme.shapes.extraLarge,
        color = colours.ground,
        contentColor = Color.White,
    ) {
        Box(Modifier.clearAndSetSemantics {}) {
            MixArt(item.day.laneId, Modifier.fillMaxWidth().height(ArtHeight))
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(FADE_FROM to Color.Transparent, FADE_TO to colours.ground)),
            )
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            SCRIM_SOLID_FROM to colours.ground.copy(alpha = SCRIM_ALPHA),
                            1f to colours.ground,
                        ),
                    ).padding(start = Spacing.s, end = Spacing.s, top = Spacing.xxl, bottom = Spacing.s),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f).padding(end = Spacing.xxs)) {
                    WholeWordsText(
                        item.name,
                        MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 28.sp),
                        maxLines = NAME_LINES,
                    )
                    Text(
                        text = item.artists,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colours.light,
                        maxLines = ARTIST_LINES,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Spacing.xxxs),
                    )
                }
                Surface(shape = CircleShape, color = colours.light, contentColor = colours.ground) {
                    Box(Modifier.size(PlaySize), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                    }
                }
            }
        }
    }
}
