package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.RewindConfig
import dev.tomasflopes.musicplayer.core.taste.score.PastScorer
import dev.tomasflopes.musicplayer.core.taste.score.TasteSignals
import kotlin.math.tanh
import kotlin.random.Random

class RewindPolicy(
    private val config: RewindConfig = RewindConfig(),
    private val past: PastScorer = PastScorer(),
    private val heard: HeardRule = HeardRule(),
) {
    fun cutoffAt(nowEpochMs: Long): Long = nowEpochMs - config.quietMs

    fun logsFrom(nowEpochMs: Long): Long = past.oldestRowFor(cutoffAt(nowEpochMs))

    fun pick(
        library: List<Song>,
        signals: TasteSignals,
        nowEpochMs: Long,
        random: Random,
    ): List<Song> {
        val lovedThen =
            past
                .songsAsOf(signals, cutoffAt(nowEpochMs))
                .filter { it.score >= config.minScoreThen }
                .associate { it.songId to it.score }
        val heardLately = heard.heard(signals.plays, sinceEpochMs = cutoffAt(nowEpochMs))
        val salt = random.nextLong()
        val ranked =
            library
                .filter { it.id in lovedThen && it.id !in heardLately }
                .map { Ranked(it, rank(it.id, lovedThen.getValue(it.id), salt)) }
                .sortedWith(compareByDescending<Ranked> { it.rank }.thenBy { it.song.id.value })
        val best = ranked.map { it.song }.cappedPerArtist(config.maxPerArtist, config.size)
        return best.spreadByArtist(config.artistGap)
    }

    private class Ranked(
        val song: Song,
        val rank: Double,
    )

    private fun rank(
        id: SongId,
        scoreThen: Double,
        salt: Long,
    ): Double = tanh(scoreThen / config.tasteScale) + config.randomWeight * seededUnit(salt, id.value)
}
