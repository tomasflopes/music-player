package dev.tomasflopes.musicplayer.ui.helper

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.helper.LookingForViewModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val CardMargin = 10.dp

/** The card when there is one to show, otherwise nothing and no space. */
@Composable
fun LookingForHost(
    modifier: Modifier = Modifier,
    viewModel: LookingForViewModel = hiltViewModel(),
) {
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    if (choices.isNotEmpty()) LookingForCard(choices, viewModel::choose, viewModel::close, modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookingForCard(
    choices: List<HelperChoice>,
    onChoose: (HelperChoice) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = CardMargin, vertical = Spacing.xxxs),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(Modifier.padding(start = Spacing.s, end = Spacing.xxs, bottom = Spacing.xxs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Looking for something else?",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClose) { Icon(Icons.Default.Close, contentDescription = "Close suggestions") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                choices.forEach { choice ->
                    FilledTonalButton(onClick = { onChoose(choice) }) {
                        Text(choice.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private val HelperChoice.label: String
    get() =
        when (this) {
            is HelperChoice.OfMix -> name
            is HelperChoice.OfList -> title
            HelperChoice.ShuffleAll -> "Shuffle all"
        }
