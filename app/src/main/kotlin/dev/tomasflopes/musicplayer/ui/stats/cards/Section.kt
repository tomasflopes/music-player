package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/** A section's title, with room for one action at the right. */
@Composable
internal fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = modifier.padding(bottom = Spacing.xs).semantics { heading() },
    )
}

@Composable
internal fun quiet() = MaterialTheme.colorScheme.onSurfaceVariant
