package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.lanes.LaneCard
import dev.tomasflopes.musicplayer.ui.lanes.LanesViewModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

/** "Today's mixes" (ADR 0156): up to four sound lanes as large cards. Nothing while there is none to show. */
class LanesSection
    @Inject
    constructor() : HomeSection {
        override val id = "lanes"
        override val order = 15

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: LanesViewModel = hiltViewModel()
            val items by viewModel.items.collectAsStateWithLifecycle()
            if (items.isEmpty()) return
            val row = rememberLazyListState()
            Column {
                SectionHeader("Today's mixes", Modifier.padding(top = Spacing.l, bottom = Spacing.xxs))
                LazyRow(
                    state = row,
                    // One card at a time, each coming to rest at the page's margin with the next one peeking in.
                    flingBehavior = rememberSnapFlingBehavior(SnapLayoutInfoProvider(row, SnapPosition.Start)),
                    contentPadding = PaddingValues(horizontal = Spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    items(items, key = { it.day.laneId }) { item ->
                        LaneCard(item, onPlay = { viewModel.start(item.day) })
                    }
                }
            }
        }
    }
