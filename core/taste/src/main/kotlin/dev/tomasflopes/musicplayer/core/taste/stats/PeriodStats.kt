package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.stats.AlbumPlays
import dev.tomasflopes.musicplayer.core.model.stats.ArtistNewSongs
import dev.tomasflopes.musicplayer.core.model.stats.ArtistPlays
import dev.tomasflopes.musicplayer.core.model.stats.SongPlays
import java.time.LocalDate

/** Songs heard for the first time ever in the period: how many, and who most of them are by. */
data class NewDiscoveries(
    val count: Int,
    val artists: List<ArtistNewSongs>,
)

/** Everything the Wrapped cards of one period show, as ids and numbers (names and covers are the screen's job). */
data class PeriodStats(
    val period: StatsPeriod,
    val totalPlays: Int,
    val topSongs: List<SongPlays>,
    val topArtists: List<ArtistPlays>,
    val topAlbums: List<AlbumPlays>,
    val listenedMs: Long,
    val newDiscoveries: NewDiscoveries,
    val mostSkipped: List<SongSkips>,
    val clock: ListeningClock,
    val comeback: Comeback?,
    /** Listened time per day of a month, or per month of a year. */
    val bars: List<Long>,
    val longestDay: DayListened?,
    /** The listened time of the period before, or of its matching stretch; null when the log cannot tell. */
    val previousListenedMs: Long?,
    /** The log's first play is in this period, so "new songs" means nothing. */
    val logStartsHere: Boolean,
    /** The period's first day, or the log's when [logStartsHere]. */
    val firstDay: LocalDate,
    val topArtistSongs: List<SongPlays>,
) {
    val isEmpty: Boolean get() = totalPlays == 0

    val minutesListened: Long get() = listenedMs / MS_PER_MINUTE

    companion object {
        private const val MS_PER_MINUTE = 60_000L

        fun empty(period: StatsPeriod) =
            PeriodStats(
                period = period,
                totalPlays = 0,
                topSongs = emptyList(),
                topArtists = emptyList(),
                topAlbums = emptyList(),
                listenedMs = 0,
                newDiscoveries = NewDiscoveries(0, emptyList()),
                mostSkipped = emptyList(),
                clock = ListeningClock.EMPTY,
                comeback = null,
                bars = PeriodTimeline.bars(period, emptyMap()),
                longestDay = null,
                previousListenedMs = null,
                logStartsHere = false,
                firstDay = period.firstDay,
                topArtistSongs = emptyList(),
            )
    }
}
