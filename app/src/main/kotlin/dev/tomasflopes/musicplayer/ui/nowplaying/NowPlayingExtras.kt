package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import dev.tomasflopes.musicplayer.ui.mixes.LocalNewMix
import dev.tomasflopes.musicplayer.ui.mixes.SaveAsMixViewModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

private val TouchHeight = 56.dp
private val DividerInset = 10.dp
private val ActionIcon = 20.dp
private const val PILL_ALPHA = 0.3f

/** Above this font scale the three parts no longer fit side by side. */
private const val ONE_LINE_FONT_SCALE = 1.15f

/** The middle part's share beside the two short ones, so its label stays on one line at 360 dp. */
private const val MIDDLE_WEIGHT = 1.3f

private val steps =
    listOf(
        Triple("Calmer", "Play calmer songs next", SteerAction.CALMER),
        Triple("More like this", "Play songs like this one next", SteerAction.MORE_LIKE_THIS),
        Triple("Harder", "Play harder songs next", SteerAction.HARDER),
    )

/**
 * Calmer, More like this and Harder (ADR 0147): they change the songs still to come, in every context. One control of
 * three equal parts, none selected; with large text, three buttons that wrap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SteerControl(onSteer: (SteerAction) -> Unit) {
    val container = Color.Black.copy(alpha = PILL_ALPHA)
    val outer = Modifier.fillMaxWidth().padding(top = Spacing.xs)
    if (LocalDensity.current.fontScale > ONE_LINE_FONT_SCALE) {
        FlowRow(
            modifier = outer,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            steps.forEach { (label, clickLabel, action) ->
                Surface(shape = CircleShape, color = container) { SteerPart(label, clickLabel) { onSteer(action) } }
            }
        }
        return
    }
    Surface(modifier = outer, shape = CircleShape, color = container) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            steps.forEachIndexed { index, (label, clickLabel, action) ->
                if (index > 0) VerticalDivider(Modifier.fillMaxHeight().padding(vertical = DividerInset))
                val weight = if (action == SteerAction.MORE_LIKE_THIS) MIDDLE_WEIGHT else 1f
                SteerPart(label, clickLabel, Modifier.weight(weight)) { onSteer(action) }
            }
        }
    }
}

@Composable
private fun SteerPart(
    label: String,
    clickLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            modifier
                .heightIn(min = TouchHeight)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { onClick(label = clickLabel, action = null) }
                .padding(horizontal = Spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Start radio (ADR 0072), Sound, and Save as mix while it is offered. */
@Composable
internal fun QuietActions(
    onStartRadio: () -> Unit,
    onShowSound: () -> Unit,
    mix: SaveAsMixViewModel = hiltViewModel(),
) {
    val offerMix by mix.offered.collectAsStateWithLifecycle()
    val openNewMix = LocalNewMix.current
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
        QuietAction(Icons.Default.Radio, "Start radio", onStartRadio)
        QuietAction(Icons.Default.GraphicEq, "Sound", onShowSound)
        if (offerMix) {
            // Opens the new-mix editor filled from the queue; nothing is saved here.
            QuietAction(Icons.Default.AutoAwesome, "Save as mix") { scope.launch { openNewMix(mix.seeds()) } }
        }
    }
}

/** Icon beside the label, or above it when large text needs the width. */
@Composable
private fun RowScope.QuietAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colour = MaterialTheme.colorScheme.onSurfaceVariant
    val modifier =
        Modifier
            .weight(1f)
            .heightIn(min = TouchHeight)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
    val image = @Composable { Icon(icon, contentDescription = null, Modifier.size(ActionIcon), tint = colour) }
    val text = @Composable {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colour, textAlign = TextAlign.Center)
    }
    if (LocalDensity.current.fontScale > ONE_LINE_FONT_SCALE) {
        Column(modifier, Arrangement.Center, Alignment.CenterHorizontally) {
            image()
            text()
        }
    } else {
        Row(modifier, Arrangement.spacedBy(Spacing.xxs, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            image()
            text()
        }
    }
}
