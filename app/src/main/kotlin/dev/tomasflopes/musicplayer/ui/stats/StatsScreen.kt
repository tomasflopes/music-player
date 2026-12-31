package dev.tomasflopes.musicplayer.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodKind
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val SectionGap = 28.dp

/** The Stats tab: a header that picks the period and the period's sections under it (ADR 0167). */
@Composable
fun StatsScreen(
    resetRequest: IntState,
    onOpenArtist: (ArtistId) -> Unit,
    onOpenAlbum: (AlbumId) -> Unit,
    onOpenStory: (StatsPeriod) -> Unit,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val period by viewModel.period.collectAsStateWithLifecycle()
    val periods by viewModel.periods.collectAsStateWithLifecycle()
    val current by viewModel.current.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.keepCurrent() }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val growth = rememberSaveable(saver = ChartGrowth.Saver) { ChartGrowth() }
    LaunchedEffect(period.key) { growth.opened(period.key) }
    var handledReset by rememberSaveable { mutableIntStateOf(resetRequest.intValue) }
    LaunchedEffect(resetRequest.intValue) {
        if (resetRequest.intValue != handledReset) {
            handledReset = resetRequest.intValue
            viewModel.showCurrentMonth()
            list.scrollToItem(0)
        }
    }
    val actions =
        remember(viewModel, onOpenArtist, onOpenAlbum, onOpenStory) {
            StatsActions(
                onOpenArtist,
                onOpenAlbum,
                viewModel::playNext,
                viewModel::addToQueue,
                onOpenStory,
                viewModel::playTop,
            )
        }
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.s),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        item(key = "header") {
            StatsHeader(
                period = period,
                periods = if (period.kind == PeriodKind.MONTH) periods.months else periods.years,
                currentYear = current.value.year,
                onShow = viewModel::show,
                onSwitch = viewModel::switchTo,
            )
        }
        val data = (state as? WrappedState.Ready)?.data ?: return@LazyColumn
        val visible = if (data.isEmpty) emptyList() else viewModel.cards.filter { it.hasContent(data) }
        if (visible.isEmpty()) {
            item(key = "empty") {
                NothingPlayed(data, current.value.year)
            }
        }
        items(visible, key = { it.id }) { card ->
            CompositionLocalProvider(LocalChartGrowth provides growth) { card.Content(data, actions, Modifier) }
        }
    }
}

@Composable
private fun NothingPlayed(
    data: WrappedData,
    currentYear: Int,
) {
    val name = periodName(data.stats.period, currentYear)
    Text(
        "Nothing played in $name" + if (data.running) " yet." else ".",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
