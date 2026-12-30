package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Big display text on one line, shrinking from [max] until it fits the width. It does not grow with the font scale.
 * With [wrapAtMin], a name still too long at [min] takes a second line, then ends in an ellipsis.
 */
@Composable
fun FitText(
    text: String,
    max: Dp,
    min: Dp,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    wrapAtMin: Boolean = false,
) {
    val density = LocalDensity.current
    val (maxSp, minSp) = with(density) { max.toSp() to min.toSp() }
    var wrapped by remember(text, maxSp, minSp) { mutableStateOf(false) }
    BasicText(
        text = text,
        modifier = modifier,
        style =
            MaterialTheme.typography.displayLarge.copy(
                color = color,
                fontSize = if (wrapped) minSp else maxSp,
                lineHeight = 0.95.em,
                letterSpacing = (-0.03).em,
            ),
        maxLines = if (wrapped) 2 else 1,
        softWrap = wrapped,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (wrapped) null else TextAutoSize.StepBased(minSp, maxSp, 1.sp),
        onTextLayout = { if (wrapAtMin && !wrapped && it.hasVisualOverflow) wrapped = true },
    )
}
