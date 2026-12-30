package dev.tomasflopes.musicplayer.core.taste

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.config.IsolationGuardConfig
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.sound.IsolationGuard
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.lists.ArtistRadioPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.RadioPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.lists.song
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixLearning
import dev.tomasflopes.musicplayer.core.taste.shuffle.BatchOrdering
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** The loudness band (ADR 0139) in the batches of the radio, the artist radio and the mix. */
class LoudnessBandBatchTest {
    private val loud = 0.9f
    private val quiet = 0.2f

    private fun by(
        id: Long,
        artist: Long = id,
    ): Song = song(id, 0).copy(artistId = ArtistId(artist), tagArtistName = "artist $artist")

    private val library = (1L..200L).map { by(it) }

    /** Song n sits at position n, so it is n - 1 away from song 1. */
    private fun space(level: ((Long) -> Float)?) =
        SoundSpace(
            LongArray(200) { it + 1L },
            1,
            FloatArray(200) { it + 1f },
            level?.let { of -> FloatArray(200) { of(it + 1L) } },
        )

    /** Even songs are quiet, odd ones loud. */
    private val mixed = space { if (it % 2 == 1L) loud else quiet }

    private val radio = RadioConfig(artistGap = 0, explorationBand = 100)
    private val mix = MixConfig(artistGap = 0, densityRank = 3, explorationBand = 100, openingPerArtist = 0)

    private fun List<Song>.ids() = map { it.id.value }

    private fun songSeed(id: Long) = MixSeed(MixSeedKind.SONG, id)

    private fun radioPick(
        space: SoundSpace,
        config: RadioConfig = radio,
        songs: List<Song> = library,
        recent: Set<Long> = emptySet(),
        guard: IsolationGuard = IsolationGuard(),
    ) = RadioPolicy(config, guard)
        .pick(songs.first(), songs, space, recent.mapTo(HashSet()) { SongId(it) }, Random(1))

    private fun radioRefill(
        space: SoundSpace,
        config: RadioConfig = radio,
        level: Double? = null,
    ) = RadioPolicy(config)
        .refill(library.first(), library, space, emptySet(), Random(1), library.take(1), emptyList(), level)

    private fun artistPick(
        space: SoundSpace,
        songs: List<Song>,
        config: RadioConfig = radio,
    ) = ArtistRadioPolicy(config, BatchOrdering.Identity)
        .pick(ArtistId(1000), songs, space, emptySet(), Random(1))

    private fun mixPick(
        space: SoundSpace,
        seeds: List<MixSeed> = listOf(songSeed(1)),
        config: MixConfig = mix,
        songs: List<Song> = library,
        learning: MixLearning = MixLearning.EMPTY,
    ) = MixEngine(config, ordering = BatchOrdering.Identity)
        .pick(seeds, songs, space, emptySet(), Random(1), learning)

    private fun mixRefill(
        space: SoundSpace,
        config: MixConfig = mix,
        level: Double? = null,
        learning: MixLearning = MixLearning.EMPTY,
    ) = MixEngine(config, ordering = BatchOrdering.Identity).refill(
        listOf(songSeed(1)),
        library,
        space,
        emptySet(),
        Random(1),
        library.take(1),
        emptyList(),
        learning,
        level,
    )

    @Test
    fun `a steered level replaces the seed's in a refill`() {
        val level = quiet.toDouble()

        listOf(radioRefill(mixed, level = level), mixRefill(mixed, level = level)).forEach { batch ->
            assertEquals(25, batch.size)
            assertTrue(batch.ids().all { it % 2 == 0L }, "batch: ${batch.ids()}")
        }
    }

    @Test
    fun `a refill without a level is the batch of before`() {
        assertEquals(radioRefill(mixed).ids(), radioRefill(mixed, level = null).ids())
        assertEquals(mixRefill(mixed).ids(), mixRefill(mixed, level = loud.toDouble()).ids())
    }

    @Test
    fun `liked levels do not widen a steered band`() {
        val learning = MixLearning.EMPTY.copy(liked = listOf(SongId(3)))
        val config = mix.copy(likedGate = 100.0)

        val batch = mixRefill(mixed, config, quiet.toDouble(), learning)

        assertTrue(batch.ids().all { it % 2 == 0L }, "batch: ${batch.ids()}")
    }

    @Test
    fun `an inside song beats a nearer outside song, exploration included`() {
        listOf(radioPick(mixed), radioRefill(mixed), mixPick(mixed), mixRefill(mixed)).forEach { batch ->
            assertEquals(25, batch.size)
            assertTrue(batch.ids().all { it % 2 == 1L }, "batch: ${batch.ids()}")
        }
    }

    @Test
    fun `the artist radio aims at the mean level of the artist's songs`() {
        // The artist's songs 1 and 2 are at 0.8 and 1.0: the target is 0.9, so only the loud odd songs are inside.
        val songs = library.map { if (it.id.value <= 2) by(it.id.value, 1000) else it }
        val space =
            space {
                if (it == 1L) {
                    0.8f
                } else if (it == 2L) {
                    1.0f
                } else if (it % 2 == 1L) {
                    loud
                } else {
                    quiet
                }
            }

        val batch = artistPick(space, songs)

        assertEquals(25, batch.size)
        assertTrue(batch.ids().drop(2).all { it % 2 == 1L }, "batch: ${batch.ids()}")
    }

    @Test
    fun `a batch is still full when only five songs are inside, and they are in it`() {
        val five = setOf(1L, 150L, 160L, 170L, 180L, 190L)
        val space = space { if (it in five) loud else quiet }
        val songs = library.map { if (it.id.value == 1L) by(1, 1000) else it }

        listOf(radioPick(space), radioRefill(space), mixPick(space), mixRefill(space), artistPick(space, songs))
            .forEach { batch ->
                assertEquals(25, batch.size)
                assertTrue(batch.ids().containsAll((five - 1L).toList()), "batch: ${batch.ids()}")
            }
    }

    @Test
    fun `the shape rules still hold with a band`() {
        // Songs 1..19 are one artist, all loud or quiet in turn; song 23 is a copy of song 21.
        val songs = library.map { if (it.id.value <= 19) by(it.id.value, 1000) else it }.toMutableList()
        songs[22] = songs[22].copy(title = songs[20].title, tagArtistName = songs[20].tagArtistName)
        val config = radio.copy(artistGap = 3)

        val batch = radioPick(mixed, config, songs, recent = setOf(21))

        assertEquals(25, batch.size)
        assertTrue(batch.count { it.artistId == ArtistId(1000) } <= 3)
        assertEquals(batch.size, batch.map { it.duplicateKey() }.toSet().size)
        assertEquals(batch.size, batch.ids().toSet().size)
        val artists = batch.map { it.artistId }
        artists.forEachIndexed { i, who -> assertTrue(who !in artists.drop(i + 1).take(3), "artist $who at $i") }
        assertTrue(batch.ids().none { it == 21L } || batch.ids().indexOf(21L) > 0)
    }

    @Test
    fun `the own-artist slots read the same ranking, inside first`() {
        // Every song counts as isolated; the seed's artist has the loud songs 101, 103 and the quiet song 2.
        val songs = library.map { if (it.id.value in setOf(1L, 2L, 101L, 103L)) by(it.id.value, 1000) else it }
        val guard = IsolationGuard(IsolationGuardConfig(thresholdPercentile = 0.0))

        val batch = radioPick(mixed, songs = songs, guard = guard)

        assertTrue(batch.ids().containsAll(listOf(101L, 103L)), "batch: ${batch.ids()}")
        assertTrue(2L !in batch.ids())
    }

    @Test
    fun `two seeds with different levels both pull songs`() {
        // Songs 1..100 are quiet and loud in turn around the first seed; the seeds are a loud one and a quiet one.
        val space =
            space {
                if (it % 3 == 0L) {
                    0.5f
                } else if (it % 3 == 1L) {
                    loud
                } else {
                    quiet
                }
            }

        val batch = mixPick(space, listOf(songSeed(1), songSeed(2)))

        assertTrue(batch.ids().any { it % 3 == 1L })
        assertTrue(batch.ids().any { it % 3 == 2L })
        assertTrue(batch.ids().none { it % 3 == 0L }, "batch: ${batch.ids()}")
    }

    @Test
    fun `a liked song outside the seeds' band widens it`() {
        val learning = MixLearning.EMPTY.copy(liked = listOf(SongId(2)))

        val batch = mixPick(mixed, learning = learning, config = mix.copy(likedGate = 100.0))

        assertTrue(batch.ids().any { it % 2 == 0L && it != 2L }, "batch: ${batch.ids()}")
    }

    @Test
    fun `opening songs come in whatever their level`() {
        // The artist's centre is loud on average, its closest song (199) is quiet.
        val songs = library.map { if (it.id.value in setOf(197L, 199L, 200L)) by(it.id.value, 1000) else it }
        val space = space { if (it == 199L) 0f else loud }

        val batch = mixPick(space, listOf(MixSeed(MixSeedKind.ARTIST, 1000)), mix.copy(openingPerArtist = 1), songs)

        assertEquals(199L, batch.first().id.value)
    }

    @Test
    fun `no tolerance, and a space without levels, give the batch of before`() {
        val off = radio.copy(loudnessTolerance = null)
        val mixOff = mix.copy(loudnessTolerance = null)
        val plain = space(null)
        val songs = library.map { if (it.id.value <= 2) by(it.id.value, 1000) else it }

        assertEquals(radioPick(plain).ids(), radioPick(mixed, off).ids())
        assertEquals(radioRefill(plain).ids(), radioRefill(mixed, off).ids())
        assertEquals(artistPick(plain, songs).ids(), artistPick(mixed, songs, off).ids())
        assertEquals(mixPick(plain).ids(), mixPick(mixed, config = mixOff).ids())
        assertEquals(mixRefill(plain).ids(), mixRefill(mixed, mixOff).ids())
        assertTrue(radioPick(plain).ids().any { it % 2 == 0L })
    }

    @Test
    fun `the tolerance must be null or in 0 to 1`() {
        listOf(-0.1, 1.1, Double.NaN).forEach { bad ->
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
                RadioConfig(loudnessTolerance = bad)
            }
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
                MixConfig(loudnessTolerance = bad)
            }
        }
    }
}
