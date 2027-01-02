package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val TileHeight = 92.dp
private val TileShape = RoundedCornerShape(20.dp)
private val NameRoom = 56.dp
private const val FADE_TO = 0.5f
private const val NAME_LINES = 2

@Composable
fun StyleTile(
    id: Int,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ground = mixColours(id).ground
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = TileHeight),
        shape = TileShape,
        color = ground,
        contentColor = Color.White,
    ) {
        Box(contentAlignment = Alignment.BottomStart) {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) {
                    MixArt(id, Modifier.matchParentSize())
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(Brush.horizontalGradient(0f to ground, FADE_TO to Color.Transparent)),
                    )
                }
            }
            Box(Modifier.padding(start = Spacing.s, end = NameRoom, top = Spacing.xs, bottom = Spacing.xs)) {
                WholeWordsText(
                    name,
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    NAME_LINES,
                )
            }
        }
    }
}
