package dev.tomasflopes.musicplayer.ui.lanes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneRotation
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/** What a lane card shows, and the day it plays. */
data class LaneItem(
    val day: LaneDay,
    val name: String,
    val artists: String,
    val cover: Song?,
)

/**
 * The cards of "Today's mixes" (ADR 0155, 0156). The day is held while the cards are collected (as ADR 0144), and a tap
 * plays the card's own day, also just after midnight. Empty while loading and when there is nothing to show.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LanesViewModel
    @Inject
    constructor(
        private val lanes: Lanes,
        private val startLane: StartLane,
        songs: SongReader,
        version: ActiveProfilerVersion,
        config: LaneConfig,
        clock: Clock,
    ) : ViewModel() {
        private val rotation = LaneRotation(config)
        private val days = DailySeed("lanes", clock)

        val items: StateFlow<List<LaneItem>> =
            days
                .during { day ->
                    combine(songs.observeSongs(), version.observe()) { library, active -> library to active }
                        .mapLatest { cards(day.date.toEpochDay()) }
                }.stateIn(viewModelScope, WhileSubscribed, emptyList())

        fun start(day: LaneDay) {
            viewModelScope.launch { startLane(day) }
        }

        private suspend fun cards(epochDay: Long): List<LaneItem> {
            val shown = rotation.lanes(epochDay)
            val seeds = lanes.seeds(lanes.snapshot(), shown.map { LaneDay(it.id, epochDay) })
            return shown.zip(seeds).filter { it.second.isNotEmpty() }.map { (lane, songs) ->
                LaneItem(
                    day = LaneDay(lane.id, epochDay),
                    name = lane.name,
                    artists = songs.distinctBy { it.artistId }.take(2).joinToString { it.tagArtistName },
                    cover = songs.firstOrNull { it.hasCover },
                )
            }
        }
    }
