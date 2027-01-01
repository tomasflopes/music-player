package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.SoundRule
import dev.tomasflopes.musicplayer.core.taste.mix.AnchorQuery
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SoundSuggestionRankerTest {
    private fun space(
        vararg points: Pair<Long, Double>,
        levels: Map<Long, Double>? = null,
    ) = SoundSpace(
        songIds = LongArray(points.size) { points[it].first },
        dim = 1,
        values = FloatArray(points.size) { points[it].second.toFloat() },
        levels = levels?.let { all -> FloatArray(points.size) { (all[points[it].first] ?: 0.0).toFloat() } },
    )

    private fun ranked(
        space: SoundSpace,
        members: List<Song>,
        candidates: List<Song>,
        scores: Map<Long, Double> = emptyMap(),
        rule: SoundRule = SoundRule(),
    ): List<Long> =
        SoundSuggestionRanker(rule, AnchorQuery(MixConfig(densityRank = 2)))
            .over(space)
            .rank(members, emptyList(), candidates, scores.mapKeys { ArtistId(it.key) })
            .map { it.id.value }

    private fun songs(vararg ids: Long) = ids.map { suggestSong(it) }

    @Test
    fun `the closest comes first`() {
        val space = space(1L to 0.0, 2L to 3.0, 3L to 1.0, 4L to 2.0)

        assertEquals(listOf(3L, 4L, 2L), ranked(space, songs(1), songs(2, 3, 4)))
    }

    @Test
    fun `a liked artist wins between songs that sound about as close`() {
        val space = space(1L to 0.0, 2L to 1.0, 3L to 1.1)

        assertEquals(listOf(3L, 2L), ranked(space, songs(1), songs(2, 3), scores = mapOf(3L to 60.0)))
    }

    @Test
    fun `a liked artist does not lift a song that sounds far away`() {
        val space = space(1L to 0.0, 2L to 1.0, 3L to 2.0)

        assertEquals(listOf(2L, 3L), ranked(space, songs(1), songs(2, 3), scores = mapOf(3L to 60.0)))
    }

    @Test
    fun `equal ranks go by song id`() {
        val space = space(1L to 0.0, 3L to 1.0, 2L to -1.0)

        assertEquals(listOf(2L, 3L), ranked(space, songs(1), songs(3, 2)))
    }

    @Test
    fun `two sounds in one playlist both bring songs`() {
        val space = space(1L to 0.0, 2L to 100.0, 3L to 1.0, 4L to 101.0, 5L to 50.0)

        assertEquals(listOf(3L, 4L), ranked(space, songs(1, 2), songs(3, 4, 5)).take(2))
    }

    @Test
    fun `a song outside the loudness band is left out`() {
        val space = space(1L to 0.0, 2L to 1.0, 3L to 2.0, levels = mapOf(1L to 0.5, 2L to 0.8, 3L to 0.6))

        assertEquals(listOf(3L), ranked(space, songs(1), songs(2, 3)))
    }

    @Test
    fun `only the closest songs are suggested`() {
        val space = space(1L to 0.0, 2L to 1.0, 3L to 2.0, 4L to 3.0)

        val shown = ranked(space, songs(1), songs(2, 3, 4), scores = mapOf(4L to 60.0), rule = SoundRule(closest = 2))

        assertEquals(listOf(2L, 3L), shown)
    }

    @Test
    fun `a playlist song under the same name is not suggested`() {
        val space = space(1L to 0.0, 2L to 1.0, 3L to 2.0)
        val copy = suggestSong(2, artist = 1).copy(title = "Song 1", tagArtistName = "Artist 1")

        assertEquals(listOf(3L), ranked(space, songs(1), listOf(copy, suggestSong(3))))
    }

    @Test
    fun `the same recording under another name is not suggested`() {
        val space = space(1L to 0.0, 2L to 0.004, 3L to 1.0)

        assertEquals(listOf(3L), ranked(space, songs(1), songs(2, 3)))
    }

    @Test
    fun `two suggestions never share a name and the better one stays`() {
        val space = space(1L to 0.0, 2L to 2.0, 3L to 1.0)
        val twin = suggestSong(2, artist = 3).copy(title = "Song 3", tagArtistName = "Artist 3")

        assertEquals(listOf(3L), ranked(space, songs(1), listOf(twin, suggestSong(3))))
    }

    @Test
    fun `songs without a sound profile are neither anchors nor suggestions`() {
        val space = space(1L to 0.0, 2L to 1.0)

        assertEquals(listOf(2L), ranked(space, songs(1, 8), songs(2, 9)))
        assertEquals(emptyList<Long>(), ranked(space, songs(8), songs(2, 9)))
    }

    @Test
    fun `a long playlist is read through anchors spread over its order`() {
        val members = (1L..41L).map { suggestSong(it) }
        val points =
            members.map { it.id.value to it.id.value * 10.0 } +
                members.map { 100 + it.id.value to it.id.value * 10.0 + 1 } +
                (50L to 13.0) + (51L to 412.0)
        val space = space(*points.toTypedArray())

        assertEquals(listOf(50L, 51L), ranked(space, members, songs(51, 50)))
    }

    @Test
    fun `the same input gives the same list`() {
        val members = (1L..60L).map { suggestSong(it) }
        val space = space(*(1L..100L).map { it to (it % 17) + it / 1_000.0 }.toTypedArray())
        val candidates = (61L..100L).map { suggestSong(it) }

        assertEquals(ranked(space, members, candidates), ranked(space, members, candidates.reversed()))
    }
}
