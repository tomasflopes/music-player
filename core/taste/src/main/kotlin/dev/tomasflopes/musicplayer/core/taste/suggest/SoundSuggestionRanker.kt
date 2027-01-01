package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.LoudnessBand
import dev.tomasflopes.musicplayer.core.taste.config.SoundRule
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.mix.AnchorQuery
import dev.tomasflopes.musicplayer.core.taste.mix.MixQuery
import dev.tomasflopes.musicplayer.core.taste.mix.MixRanking
import kotlin.math.tanh

class SoundSuggestionRanker(
    private val rule: SoundRule = SoundRule(),
    private val query: MixQuery = AnchorQuery(),
) {
    fun over(space: SoundSpace) = Run(space)

    private class Near(
        val song: Song,
        val row: Int,
        val key: Double,
    )

    inner class Run(
        private val space: SoundSpace,
    ) {
        private var anchors: List<Int> = emptyList()
        private var ranking: MixRanking? = null

        fun rank(
            members: List<Song>,
            dismissed: List<Song>,
            candidates: List<Song>,
            artistScores: Map<ArtistId, Double>,
        ): List<Song> {
            val memberRows = members.map { space.indexOf(it.id.value) }.filter { it >= 0 }
            val ranking = rankingFor(spread(memberRows)) ?: return emptyList()
            val levels = space.levels
            val band =
                LoudnessBand(
                    space,
                    levels?.let { all -> anchors.map { all[it].toDouble() } }.orEmpty(),
                    rule.loudnessTolerance,
                )
            val known = members + dismissed
            val knownRows = known.map { space.indexOf(it.id.value) }.filter { it >= 0 }
            val knownKeys = known.mapTo(HashSet()) { it.duplicateKey() }
            return candidates
                .mapNotNull { song ->
                    val row = space.indexOf(song.id.value)
                    if (row < 0) null else Near(song, row, ranking.keyOf(row))
                }.sortedWith(compareBy<Near> { it.key }.thenBy { it.song.id.value })
                .take(rule.closest)
                .filter { near ->
                    band.contains(near.row) && knownRows.none { space.distance(near.row, it) < rule.sameRecording }
                }.map { it to it.song.duplicateKey() }
                .filter { (_, key) -> key !in knownKeys }
                .sortedWith(
                    compareBy<Pair<Near, String>> { (near, _) -> near.key - nudge(near.song, artistScores) }
                        .thenBy { (near, _) -> near.song.id.value },
                ).distinctBy { it.second }
                .map { it.first.song }
        }

        private fun rankingFor(rows: List<Int>): MixRanking? {
            if (rows != anchors) {
                anchors = rows
                ranking = query.ranking(space, rows.map { space.centroid(listOf(it)) })
            }
            return ranking
        }
    }

    private fun spread(rows: List<Int>): List<Int> =
        if (rows.size <= rule.anchors) rows else List(rule.anchors) { rows[it * rows.size / rule.anchors] }

    private fun nudge(
        song: Song,
        artistScores: Map<ArtistId, Double>,
    ): Double = rule.tasteWeight * tanh((artistScores[song.artistId] ?: 0.0) / rule.scale)
}
