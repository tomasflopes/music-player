package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController

/**
 * Plays [period]'s most played songs in order, best first (ADR 0169), from [from] when a song was tapped. A song
 * no longer in the library is left out.
 */
internal suspend fun PlaybackController.playTopSongs(
    period: StatsPeriod,
    source: PeriodStatsSource,
    resolver: WrappedDataResolver,
    from: SongId? = null,
) {
    val songs = resolver.rank(source.topSongs(period)).map { it.song }
    if (songs.isEmpty()) return
    val start = songs.indexOfFirst { it.id == from }.coerceAtLeast(0)
    play(PlayRequest(songs.map { it.ref }, start, shuffle = false, PlaySource.STATS, picked = from != null))
}
