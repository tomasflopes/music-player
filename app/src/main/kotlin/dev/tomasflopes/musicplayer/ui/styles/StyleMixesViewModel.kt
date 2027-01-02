package dev.tomasflopes.musicplayer.ui.styles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.styles.StyleSource
import dev.tomasflopes.musicplayer.core.model.styles.Styles
import dev.tomasflopes.musicplayer.core.taste.lanes.stylesOfDay
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
import dev.tomasflopes.musicplayer.core.taste.lists.ListDay
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.lanes.LaneItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StyleMixesViewModel
    @Inject
    constructor(
        private val lanes: Lanes,
        private val startLane: StartLane,
        songs: SongReader,
        styles: StyleSource,
        clock: Clock,
    ) : ViewModel() {
        private val days = DailySeed("styles", clock)

        val items: StateFlow<List<LaneItem>> =
            days
                .during { day ->
                    combine(songs.observeSongs(), styles.observe()) { _, styled -> styled }
                        .mapLatest { cards(day, it) }
                }.stateIn(viewModelScope, WhileSubscribed, emptyList())

        fun start(day: LaneDay) {
            viewModelScope.launch { startLane(day) }
        }

        private suspend fun cards(
            day: ListDay,
            styled: Styles,
        ): List<LaneItem> {
            if (styled.styles.isEmpty()) return emptyList()
            val epochDay = day.date.toEpochDay()
            val names = styled.styles.associate { it.id to it.name }
            val shown = stylesOfDay(names.keys, epochDay).map { LaneDay(it, epochDay) }
            val seeds = lanes.seeds(lanes.snapshot(), shown)
            return shown.zip(seeds).filter { it.second.isNotEmpty() }.map { (style, songs) ->
                LaneItem(
                    day = style,
                    name = names.getValue(style.laneId),
                    artists = songs.distinctBy { it.artistId }.take(2).joinToString { it.tagArtistName },
                    cover = songs.firstOrNull { it.hasCover },
                )
            }
        }
    }
