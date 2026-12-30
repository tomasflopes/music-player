package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val RowHeight = 56.dp
private val TitleMaxSize = 26.sp
private val TitleMinSize = 20.sp
private val TitleLineHeight = 1.2.em

/**
 * The one row above a list (ADR 0163, 0171): back, title over its count, Shuffle and [more], the "More options"
 * button.
 */
@Composable
fun CompactRow(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onShuffle: () -> Unit,
    canShuffle: Boolean,
    more: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = RowHeight).padding(horizontal = Spacing.xxxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xxs)) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall.copy(lineHeight = TitleLineHeight),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = TitleMinSize, maxFontSize = TitleMaxSize),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RoundButton(Icons.Default.Shuffle, "Shuffle", onShuffle, primary = true, enabled = canShuffle)
        more()
    }
}
