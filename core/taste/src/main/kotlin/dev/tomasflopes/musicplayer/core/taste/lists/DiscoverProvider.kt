package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

/**
 * Songs not heard yet ([HeardRule]), led by the artists the owner likes and, with [SoundAwareDiscoverPolicy], by
 * songs that sound like the owner's liked songs (design §7.7, ADR 0063, 0071). The work is the [rule]'s; this class
 * feeds it the library, the set of heard songs, the artist and song scores and the sound space, and re-picks when
 * any of them changes. The random part is seeded by the local day of [days] (ADR 0144): the same list all day, also
 * after a restart, another one the next day, and no reshuffle while it is open. Picking runs on [computeOn] because
 * it walks the whole library.
 *
 * [vectors] may be `null` (no sound known): the rule then gets no space and a sound-aware rule falls back to the
 * artist-only list.
 */
class DiscoverProvider(
    private val songs: SongReader,
    private val heard: HeardSongSource,
    private val board: ScoreBoard,
    private val rule: DiscoverRule,
    private val days: DailySeed,
    private val vectors: SoundVectorSource? = null,
    private val computeOn: CoroutineContext = Dispatchers.Default,
) : DynamicListProvider {
    override val id = ID
    override val title = "Discover"
    override val order = 20
    override val playSource = PlaySource.DISCOVER

    override fun songs(): Flow<List<Song>> = days.during(::picks).flowOn(computeOn).distinctUntilChanged()

    override fun hold(): AutoCloseable = days.hold()

    private fun picks(day: ListDay): Flow<List<Song>> =
        combine(
            songs.observeSongs(),
            heard.observeHeardIds(),
            board.observeArtistRanked(),
            board.observeRanked(),
            space(),
        ) { library, known, artists, songScores, space ->
            val input = DiscoverInput(library, known, artists.associate { it.artistId to it.score }, songScores, space)
            rule.pick(input, Random(day.seed))
        }

    /** The space is built once per process (ADR 0069), so asking on every collection is cheap. */
    private fun space(): Flow<SoundSpace?> = flow { emit(vectors?.space()) }

    companion object {
        const val ID = "discover"
    }
}
