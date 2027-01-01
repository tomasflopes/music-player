package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.stats.SongPlays
import dev.tomasflopes.musicplayer.core.taste.stats.ListeningClock
import dev.tomasflopes.musicplayer.core.taste.stats.NewDiscoveries
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.fakes.testAlbum
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.ui.stats.cards.DiscoveriesCard
import dev.tomasflopes.musicplayer.ui.stats.cards.ListeningClockCard
import dev.tomasflopes.musicplayer.ui.stats.cards.MinutesListenedCard
import dev.tomasflopes.musicplayer.ui.stats.cards.MostSkippedCard
import dev.tomasflopes.musicplayer.ui.stats.cards.StoryCard
import dev.tomasflopes.musicplayer.ui.stats.cards.TopAlbumsCard
import dev.tomasflopes.musicplayer.ui.stats.cards.TopArtistsCard
import dev.tomasflopes.musicplayer.ui.stats.cards.TopSongsCard
import dev.tomasflopes.musicplayer.ui.stats.cards.showsNewSongs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.YearMonth

class WrappedCardsTest {
    private val cards: List<WrappedCard> =
        listOf(
            StoryCard(emptySet()),
            TopSongsCard(),
            TopArtistsCard(),
            TopAlbumsCard(),
            MinutesListenedCard(),
            DiscoveriesCard(),
            MostSkippedCard(),
            ListeningClockCard(),
        )
    private val period = StatsPeriod.Month(YearMonth.of(2026, 11))
    private val empty =
        WrappedData(PeriodStats.empty(period), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), null)

    private fun full(): WrappedData {
        val song = testSong(1)
        val clock = ListeningClock.EMPTY.copy(playsByHour = List(ListeningClock.HOURS) { if (it == 9) 5 else 0 })
        val stats =
            PeriodStats.empty(period).copy(
                totalPlays = 5,
                topSongs = listOf(SongPlays(song.id, 5)),
                listenedMs = 600_000,
                newDiscoveries = NewDiscoveries(3, emptyList()),
                clock = clock,
            )
        return WrappedData(
            stats = stats,
            topSongs = listOf(RankedSong(song, 5)),
            topArtists = listOf(RankedArtist(ArtistId(1), "Artist", 5)),
            topAlbums = listOf(RankedAlbum(testAlbum(1, "Album", "Artist"), song, 5)),
            mostSkipped = listOf(RankedSong(song, 3)),
            newArtists = listOf(RankedArtist(ArtistId(1), "Artist", 3)),
            comeback = ComebackData(RankedArtist(ArtistId(1), "Artist", 9), previousPlays = 2),
            closed = true,
        )
    }

    @Test
    fun `the sections are registered in the screen's order`() {
        assertEquals(
            listOf(
                "story",
                "minutes",
                "top_artists",
                "top_songs",
                "new_and_comeback",
                "clock",
                "top_albums",
                "most_skipped",
            ),
            cards.sortedBy { it.order }.map { it.id },
        )
    }

    @Test
    fun `new songs mean nothing where the log starts, but a comeback still shows`() {
        val started = full().let { it.copy(stats = it.stats.copy(logStartsHere = true)) }
        val card = cards.first { it.id == "new_and_comeback" }

        assertTrue(showsNewSongs(full().stats))
        assertFalse(showsNewSongs(started.stats))
        assertTrue(card.hasContent(started))
        assertFalse(card.hasContent(started.copy(comeback = null)))
    }

    @Test
    fun `ids and orders are unique`() {
        assertEquals(cards.size, cards.map { it.id }.toSet().size)
        assertEquals(cards.size, cards.map { it.order }.toSet().size)
    }

    @Test
    fun `no card has content in an empty period`() = cards.forEach { assertFalse(it.hasContent(empty), it.id) }

    @Test
    fun `every card has content when its data is there`() = cards.forEach { assertTrue(it.hasContent(full()), it.id) }

    @Test
    fun `less than a minute listened is not worth a card`() {
        val minutes = cards.first { it.id == "minutes" }
        val under = full().let { it.copy(stats = it.stats.copy(listenedMs = 59_999)) }

        assertFalse(minutes.hasContent(under))
    }

    @Test
    fun `an album without a cover song still counts`() {
        val data = full().let { it.copy(topAlbums = listOf(RankedAlbum(testAlbum(1, "Album", "Artist"), null, 5))) }

        assertTrue(cards.first { it.id == "top_albums" }.hasContent(data))
    }
}
