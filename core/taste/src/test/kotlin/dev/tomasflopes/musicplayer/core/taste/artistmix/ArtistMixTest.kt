package dev.tomasflopes.musicplayer.core.taste.artistmix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.testSong
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixLearning
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset
import kotlin.random.Random

private const val DAY_MS = 86_400_000L
private const val DURATION = 200_000L
private const val SONGS_EACH = 100L
private const val MONDAY = 19_999L - 19_999L % 7

private fun song(
    artist: Long,
    number: Long,
    title: String = "Song $artist $number",
) = testSong(artist * SONGS_EACH + number, title, artistId = artist).copy(durationMs = DURATION)

private fun artist(
    id: Long,
    songs: Int = 8,
) = (1L..songs).map { song(id, it) }

private fun space(songs: List<Song>): SoundSpace {
    val ids = songs.map { it.id.value }.sorted().toLongArray()
    return SoundSpace(ids, 1, FloatArray(ids.size) { it * 0.001f }, FloatArray(ids.size))
}

private fun plays(
    songs: List<Song>,
    at: Long = 0,
    listenedMs: Long = DURATION / 2,
) = songs.map {
    PlayEvent(it.id, at, listenedMs, DURATION, EndedBy.COMPLETED, PlaySource.SONGS, StartedBy.PICKED, false)
}

class ArtistMixDaysTest {
    private val days = ArtistMixDays()

    private fun pick(
        library: List<Song>,
        day: Long = MONDAY,
        events: List<PlayEvent> = plays(library),
        space: SoundSpace = space(library),
    ) = days.artists(day, ZoneOffset.UTC, library, space, events).map { it.value }

    private fun library(artists: Int) = (1L..artists).flatMap { artist(it) }

    @Test
    fun `five different enjoyed songs and eight with a profile qualify`() {
        val library = artist(1)
        val enjoyed = plays(library.take(5))

        assertEquals(listOf(1L), pick(library, events = enjoyed))
        assertTrue(pick(library, events = plays(library.take(4)) + plays(library.take(4))).isEmpty())
        assertTrue(pick(library, events = plays(library, listenedMs = DURATION / 2 - 1)).isEmpty())
        assertTrue(pick(library, events = enjoyed, space = space(library.take(7))).isEmpty())
        val copies = (1L..8L).map { song(1, it, if (it <= 5) "Same" else "Song $it") }
        assertTrue(pick(copies, events = plays(copies.take(5))).isEmpty())
    }

    @Test
    fun `four a day and no artist twice in a week of 28`() {
        val week = (MONDAY until MONDAY + 7).map { pick(library(28), it) }

        assertTrue(week.all { it.size == 4 })
        assertEquals((1L..28L).toList(), week.flatten().sorted())
    }

    @Test
    fun `plays within the week change no card of it`() {
        val library = library(40)
        val known = plays(library.filter { it.artistId.value <= 30 })
        val later = plays(library, at = MONDAY * DAY_MS)

        for (day in MONDAY until MONDAY + 7) {
            assertEquals(pick(library, day, known), pick(library, day, known + later))
        }
    }

    @Test
    fun `fewer than 28 artists go round again, never twice a day`() {
        for (artists in listOf(27, 5)) {
            val week = (MONDAY until MONDAY + 7).map { pick(library(artists), it) }

            assertTrue(week.all { it.size == 4 && it.toSet().size == 4 })
            assertEquals(artists, week.flatten().toSet().size)
            week.flatten().forEachIndexed { index, id -> assertEquals(week.flatten()[index % artists], id) }
        }
    }

    @Test
    fun `three artists show three and none shows nothing`() {
        assertEquals(listOf(1L, 2L, 3L), pick(library(3)).sorted())
        assertTrue(pick(library(3), events = emptyList()).isEmpty())
    }
}

class ArtistMixBatchTest {
    private val mix = ArtistMix(MixEngine())
    private val others = (2L..30L).flatMap { artist(it, 3) }

    private fun batch(
        library: List<Song>,
        recent: Set<SongId> = emptySet(),
        learning: MixLearning = MixLearning.EMPTY,
        exclude: List<Song> = emptyList(),
        seed: Int = 1,
    ) = mix.batch(ArtistId(1), library, space(library), recent, Random(seed), learning, exclude)

    private fun List<Song>.own() = filter { it.artistId.value == 1L }

    private fun assertNoNeighbours(songs: List<Song>) =
        assertTrue(songs.zipWithNext().none { (a, b) -> a.artistId == b.artistId })

    @Test
    fun `eight by the artist, seventeen similar, spread out`() {
        val batch = batch(artist(1, 12) + others)

        assertEquals(8, batch.own().size)
        assertEquals(25, batch.size)
        assertEquals(25, batch.map { it.id }.toSet().size)
        assertNoNeighbours(batch)
    }

    @Test
    fun `with very few similar songs they still part the artist's`() {
        val batch = batch(artist(1, 8) + artist(2, 2))

        assertEquals(listOf(1L, 2L, 1L, 2L, 1L, 1L), batch.take(6).map { it.artistId.value })
    }

    @Test
    fun `few songs left let the engine fill the batch`() {
        val batch = batch(artist(1, 3) + others)

        assertEquals(3, batch.own().size)
        assertEquals(25, batch.size)
    }

    @Test
    fun `no two copies of one song`() {
        val copies = (1L..12L).map { song(1, it, "Song ${it % 4}") }

        assertEquals(
            4,
            batch(copies + others)
                .own()
                .map { it.duplicateKey() }
                .toSet()
                .size,
        )
        assertEquals(4, batch(copies + others).own().size)
    }

    @Test
    fun `recent songs come only when the others run out, banned ones never`() {
        val library = artist(1, 12) + others
        val own = library.own().map { it.id }

        val batch = batch(library, recent = own.take(6).toSet(), learning = MixLearning(banned = setOf(own.last())))

        val picked = batch.own().map { it.id }.toSet()
        assertTrue(picked.containsAll(own.drop(6).dropLast(1)))
        assertEquals(8, picked.size)
        assertTrue(own.last() !in picked)
    }

    @Test
    fun `a song played in this mix lately ranks lower`() {
        val library = artist(1, 12) + others
        val played =
            library
                .own()
                .take(4)
                .map { it.id }
                .toSet()

        val picked = batch(library, learning = MixLearning(playedInMix = played)).own().map { it.id }

        assertTrue(picked.none { it in played })
    }

    @Test
    fun `a refill repeats nothing and goes on with similar songs when his are used`() {
        val library = artist(1, 12) + others
        val first = batch(library)
        val second = batch(library, exclude = first, seed = 2)
        val third = batch(library, exclude = first + second, seed = 3)

        assertEquals(4, second.own().size)
        assertTrue(third.own().isEmpty())
        assertTrue(third.isNotEmpty())
        val all = first + second + third
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }
}
