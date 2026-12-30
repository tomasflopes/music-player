package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/** The title of a group of rows, with an action ("See all" unless named) when [onSeeAll] is given. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    actionLabel: String = "See all",
    verticalPadding: Dp = Spacing.xxs,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = Spacing.s, end = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).padding(vertical = verticalPadding),
        )
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) { Text(actionLabel) }
        }
    }
}
