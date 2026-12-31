package dev.tomasflopes.musicplayer.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.ui.components.ScreenTitle
import dev.tomasflopes.musicplayer.ui.settings.SettingsRoute
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/** [onNavigate] opens a route; sections use it to leave Home (a list card opens its screen). */
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val scan by viewModel.scan.collectAsStateWithLifecycle()
    HomeContent(viewModel.sections, scan, viewModel::shuffleAll, onNavigate)
}

/** The registered sections in order, under the title and, while a scan runs or has failed, its progress. */
@Composable
private fun HomeContent(
    sections: List<HomeSection>,
    scan: ScanProgress,
    onShuffleAll: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.s)) {
        item(key = "title") { HomeTitle(onShuffleAll, onOpenSettings = { onNavigate(SettingsRoute.ROUTE) }) }
        scan.label()?.let { label ->
            item(key = "scan") {
                ScanStatus(label, Modifier.padding(start = Spacing.s, end = Spacing.s, bottom = Spacing.xxs))
            }
        }
        items(sections, key = { it.id }) { section -> section.Content(onNavigate) }
    }
}

/** Above this font scale the title and the pill no longer fit side by side. */
private const val ONE_LINE_FONT_SCALE = 1.15f

/** The Home title with Shuffle all one tap away, and the way in to Settings. */
@Composable
private fun HomeTitle(
    onShuffleAll: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val oneLine = LocalDensity.current.fontScale <= ONE_LINE_FONT_SCALE
    Column {
        Row(
            modifier = if (oneLine) Modifier.roomUnderPill() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScreenTitle("Home", Modifier.weight(1f))
            if (oneLine) ShuffleAllPill(onShuffleAll)
            IconButton(onClick = onOpenSettings, modifier = Modifier.padding(horizontal = Spacing.xxxs)) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!oneLine) ShuffleAllPill(onShuffleAll, Modifier.padding(start = Spacing.s, bottom = Spacing.l))
    }
}

private val PillHeight = 48.dp

private fun Modifier.roomUnderPill() =
    layout { measurable, constraints ->
        val row = measurable.measure(constraints)
        val below = Spacing.l.roundToPx() - (row.height - PillHeight.roundToPx()) / 2
        layout(row.width, row.height + below.coerceAtLeast(0)) { row.place(0, 0) }
    }

@Composable
private fun ShuffleAllPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = PillHeight)) {
        Icon(Icons.Default.Shuffle, contentDescription = null)
        Spacer(Modifier.width(Spacing.xxs))
        Text("Shuffle all")
    }
}
