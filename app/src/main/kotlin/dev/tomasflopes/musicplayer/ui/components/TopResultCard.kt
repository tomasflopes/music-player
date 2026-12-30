package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.art.quietOnTint
import dev.tomasflopes.musicplayer.ui.theme.Spacing

val TopPictureSize = 72.dp
private val MinNameWidth = 120.dp

/** What a top result's round buttons can be. */
enum class TopButton(
    val label: String,
) {
    SHUFFLE("Shuffle"),
    PLAY_IN_ORDER("Play in order"),
    PLAY("Play"),
}

/** Whether a card [width] wide leaves the name too little room beside [count] round controls in a line. */
internal fun stacksButtons(
    width: Dp,
    count: Int,
): Boolean = width - TopPictureSize - Spacing.xs - (Spacing.xxl + Spacing.xxs) * count < MinNameWidth

/**
 * The best match of a search: its picture, name and kind, and round buttons, the first one orange, on the [tint] of
 * the result. [onClick] makes the whole card tappable; the buttons and the [menu] keep their own action.
 */
@Composable
fun TopResultCard(
    title: String,
    subtitle: String,
    tint: Color,
    leading: @Composable () -> Unit,
    buttons: List<TopButton>,
    onButton: (TopButton) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    menu: (@Composable () -> Unit)? = null,
    mark: PlayingMark? = null,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = tint, contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        BoxWithConstraints(Modifier.padding(Spacing.s)) {
            val controls = buttons.size + if (menu == null) 0 else 1
            val stacked = stacksButtons(maxWidth, controls)
            Row(verticalAlignment = Alignment.CenterVertically) {
                leading()
                Column(Modifier.weight(1f).padding(horizontal = Spacing.xs)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.marked(mark),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = quietOnTint(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val round: @Composable () -> Unit = {
                    buttons.forEachIndexed { index, button ->
                        RoundButton(
                            if (button == TopButton.SHUFFLE) Icons.Default.Shuffle else Icons.Default.PlayArrow,
                            button.label,
                            onClick = { onButton(button) },
                            primary = index == 0,
                        )
                    }
                    menu?.invoke()
                }
                if (stacked) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { round() }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { round() }
                }
            }
        }
    }
}
