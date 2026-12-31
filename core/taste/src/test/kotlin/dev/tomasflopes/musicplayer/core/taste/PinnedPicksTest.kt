package dev.tomasflopes.musicplayer.core.taste

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.sound.IsolationGuard
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.lists.ArtistRadioPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.RadioPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.song
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixLearning
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

private const val SONGS = 400
private const val PROFILED = 394
private const val FIRST_OUTLIER = 389L
private const val BIG_ARTIST = 1L
private const val DIMENSIONS = 3

class PinnedPicksTest {
    private val library: List<Song> = (1L..SONGS).map(::invented)
    private val space = space(withLevels = true)
    private val unlevelled = space(withLevels = false)
    private val recent = (1L..SONGS).filter { it % 6 == 0L }.mapTo(HashSet()) { SongId(it) }
    private val queued = listOf(17L, 22L, 62L, 107L, 152L, 197L, 242L).map(::byId)
    private val preceding = listOf(ArtistId(BIG_ARTIST), ArtistId(9), ArtistId(16))
    private val mixSeeds =
        listOf(
            MixSeed(MixSeedKind.ARTIST, BIG_ARTIST),
            MixSeed(MixSeedKind.SONG, 22),
            MixSeed(MixSeedKind.ARTIST, 9),
            MixSeed(MixSeedKind.SONG, 63),
        )
    private val learning =
        MixLearning(
            liked = listOf(27L, 33L, 44L, 390L, 399L, 71L, 88L).map(::SongId),
            banned = (1L..SONGS).filter { it % 13 == 0L }.mapTo(HashSet()) { SongId(it) },
            playedInMix = (1L..SONGS).filter { it % 4 == 1L }.mapTo(HashSet()) { SongId(it) },
            informativeRows = 70,
        )

    private fun invented(id: Long): Song {
        val artist = if (id % 9 == 0L || id == FIRST_OUTLIER) BIG_ARTIST else id * 7 % 47 + 2
        val plain = song(id, 0).copy(artistId = ArtistId(artist), tagArtistName = "artist $artist")
        return when {
            id % 41 == 0L -> {
                val twin = id - 1
                plain.copy(title = "Song $twin", tagArtistName = invented(twin).tagArtistName)
            }
            id % 53 == 0L -> plain.copy(fileName = "${id - 5}.mp3")
            else -> plain
        }
    }

    private fun byId(id: Long): Song = library[(id - 1).toInt()]

    private fun noise(
        id: Long,
        salt: Int,
    ): Float = ((id * id * 31 + id * 577 * (salt + 1) + salt * 131) % 1009).toFloat() / 1009f

    private fun coordinate(
        id: Long,
        axis: Int,
    ): Float =
        if (id >= FIRST_OUTLIER) {
            30f + (id - FIRST_OUTLIER) * 6f + axis
        } else {
            (id % 5) * (axis + 1) * 0.8f + noise(id, axis) * 2f
        }

    private fun space(withLevels: Boolean): SoundSpace {
        val ids = LongArray(PROFILED) { it + 1L }
        val values = FloatArray(PROFILED * DIMENSIONS) { coordinate(ids[it / DIMENSIONS], it % DIMENSIONS) }
        val levels = FloatArray(PROFILED) { 0.2f + noise(ids[it], DIMENSIONS) * 0.6f }
        return SoundSpace(ids, DIMENSIONS, values, levels.takeIf { withLevels })
    }

    private fun pinned(draw: (Random) -> List<Song>): String {
        val random = Random(42)
        val ids = draw(random).map { it.id.value }
        return ids.joinToString(",") + " next=" + random.nextInt()
    }

    private fun radio(
        seed: Long,
        within: SoundSpace = space,
    ) = pinned { RadioPolicy().pick(byId(seed), library, within, recent, it) }

    private fun radioRefill(
        seed: Long,
        level: Double? = null,
        within: SoundSpace = space,
    ) = pinned { RadioPolicy().refill(byId(seed), library, within, recent, it, queued, preceding, level) }

    private fun artistRadio(
        artist: Long,
        within: SoundSpace = space,
    ) = pinned { ArtistRadioPolicy().pick(ArtistId(artist), library, within, recent, it) }

    private fun mix(
        seeds: List<MixSeed> = mixSeeds,
        within: SoundSpace = space,
    ) = pinned { MixEngine().pick(seeds, library, within, recent, it, learning) }

    private fun mixRefill(
        level: Double? = null,
        seeds: List<MixSeed> = mixSeeds,
        within: SoundSpace = space,
    ) = pinned { MixEngine().refill(seeds, library, within, recent, it, queued, preceding, learning, level) }

    @Test
    fun `the invented library reaches the isolated seed branch`() {
        val guard = IsolationGuard()

        assertTrue(guard.isIsolated(space, space.indexOf(FIRST_OUTLIER)))
        assertTrue(!guard.isIsolated(space, space.indexOf(22)))
    }

    @Test
    fun `radio picks`() {
        assertEquals(
            "22,57,232,272,377,382,347,27,77,82,327,187,180," +
                "42,257,213,362,117,142,357,287,217,262,147,69" +
                " next=-408207414",
            radio(22),
        )
        assertEquals(
            "389,392,359,84,49,189,149,179,13,224,9,59,169," +
                "154,354,114,167,39,184,199,374,124,194,89,218" +
                " next=-408207414",
            radio(FIRST_OUTLIER),
        )
        assertEquals(
            "22,57,232,97,62,272,377,242,53,277,387,32,37," +
                "382,2,347,13,207,317,212,112,77,27,82,253" +
                " next=-408207414",
            radio(22, unlevelled),
        )
    }

    @Test
    fun `radio refills`() {
        assertEquals(
            "57,232,272,377,382,347,27,77,82,327,187,117,42," +
                "257,362,213,180,142,357,287,217,262,147,127,69" +
                " next=-408207414",
            radioRefill(22),
        )
        assertEquals(
            "112,317,252,7,247,177,292,47,51,92,87,372,297," +
                "227,178,157,200,312,367,358,346,183,53,148,121" +
                " next=-408207414",
            radioRefill(22, level = 0.75),
        )
        assertEquals(
            "392,359,189,84,49,149,179,9,13,224,59,169,354," +
                "154,114,39,167,184,199,374,124,194,89,63,218" +
                " next=-408207414",
            radioRefill(FIRST_OUTLIER),
        )
        assertEquals(
            "57,232,97,272,377,382,277,387,32,37,53,2,347," +
                "207,317,13,212,112,27,77,82,327,7,187,253" +
                " next=-408207414",
            radioRefill(22, within = unlevelled),
        )
        assertEquals(
            "57,232,97,272,377,382,277,387,32,37,53,2,347," +
                "207,317,13,212,112,27,77,82,327,7,187,253" +
                " next=-408207414",
            radioRefill(22, level = 0.75, within = unlevelled),
        )
    }

    @Test
    fun `artist radio picks`() {
        assertEquals(
            "137,27,69,343,277,347,213,338,382,272,182,208,267," +
                "282,28,162,123,322,262,52,127,82,335,337,297" +
                " next=1570977101",
            artistRadio(BIG_ARTIST),
        )
        assertEquals(
            "180,257,221,321,256,266,166,36,356,377,217,176,141," +
                "213,26,236,351,69,301,71,226,271,286,362,142" +
                " next=1563954632",
            artistRadio(9),
        )
        assertEquals(
            "51,381,377,351,221,21,151,167,306,91,56,196,231," +
                "286,376,236,161,346,87,166,81,26,341,256,142" +
                " next=1563954632",
            artistRadio(9, unlevelled),
        )
    }

    @Test
    fun `mix picks`() {
        assertEquals(
            "300,88,27,227,231,176,272,69,162,1,158,62,248," +
                "297,22,382,236,347,200,213,335,232,123,71,283" +
                " next=-1290681811",
            mix(),
        )
        assertEquals(
            "243,69,57,347,335,343,187,22,27,142,382,272,262," +
                "300,42,362,327,287,213,253,127,82,147,232,180" +
                " next=1100018433",
            mix(listOf(MixSeed(MixSeedKind.SONG, 22))),
        )
        assertEquals(
            "231,1,71,347,368,382,27,176,152,376,328,248,53," +
                "236,162,123,22,232,200,227,213,51,88,283,297" +
                " next=1563954632",
            mix(within = unlevelled),
        )
    }

    @Test
    fun `mix refills`() {
        assertEquals(
            "227,248,102,272,176,47,88,335,343,200,300,18,231," +
                "71,232,347,63,382,69,158,283,123,253,213,27" +
                " next=1224831503",
            mixRefill(),
        )
        assertEquals(
            "196,112,31,346,48,198,292,368,178,183,56,358,367," +
                "148,53,121,47,200,51,158,75,7,203,83,227" +
                " next=2079073119",
            mixRefill(level = 0.75),
        )
        assertEquals(
            "327,187,253,205,243,147,362,69,272,262,42,27,335," +
                "300,82,232,287,127,382,343,57,142,213,63,347" +
                " next=1100018433",
            mixRefill(seeds = listOf(MixSeed(MixSeedKind.SONG, 22))),
        )
        assertEquals(
            "368,272,248,18,328,176,123,53,158,231,71,51,63," +
                "83,213,283,347,382,227,200,380,232,376,27,88" +
                " next=-1290681811",
            mixRefill(within = unlevelled),
        )
        assertEquals(
            "368,272,248,18,328,176,123,53,158,231,71,51,63," +
                "83,213,283,347,382,227,200,380,232,376,27,88" +
                " next=-1290681811",
            mixRefill(level = 0.75, within = unlevelled),
        )
    }

    @Test
    fun `a seed without a point gives nothing and draws nothing`() {
        val untouched = " next=" + Random(42).nextInt()

        assertEquals(untouched, radio(SONGS.toLong()))
        assertEquals(untouched, radioRefill(SONGS.toLong()))
        assertEquals(untouched, artistRadio(999))
        assertEquals(untouched, mix(listOf(MixSeed(MixSeedKind.SONG, SONGS.toLong()))))
        assertEquals(untouched, mixRefill(seeds = emptyList()))
    }
}
