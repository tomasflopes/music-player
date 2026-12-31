package dev.tomasflopes.musicplayer.core.taste.score

import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig

class PastScorer(
    private val config: TasteConfig = TasteConfig(),
) {
    private val scorer = TasteScorer(config)

    fun oldestRowFor(asOfEpochMs: Long): Long = asOfEpochMs - config.decay.horizonMs

    fun songsAsOf(
        signals: TasteSignals,
        asOfEpochMs: Long,
    ): List<SongScore> {
        val range = oldestRowFor(asOfEpochMs) until asOfEpochMs
        val before =
            TasteSignals(
                plays = signals.plays.filter { it.startedAtEpochMs in range },
                playlistAdds = signals.playlistAdds.filter { it.atEpochMs in range },
                searches = signals.searches.filter { it.atEpochMs in range },
            )
        return scorer.scoreAll(before, emptyMap(), asOfEpochMs).songs
    }
}
