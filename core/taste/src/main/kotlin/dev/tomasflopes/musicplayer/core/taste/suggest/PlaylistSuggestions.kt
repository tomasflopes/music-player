package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongArtists
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistDismissals
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistReader
import dev.tomasflopes.musicplayer.core.model.ports.SongArtistSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.SuggestionConfig
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.coroutines.CoroutineContext

enum class SuggestionPlace { PLAYLIST_PAGE, NEW_PLAYLIST_PICKER }

class PlaylistSuggestions(
    private val playlists: PlaylistReader,
    private val dismissals: PlaylistDismissals,
    private val library: SongReader,
    private val artists: SongArtistSource,
    private val board: ScoreBoard,
    private val ranker: SuggestionRanker,
    private val vectors: SoundVectorSource,
    private val soundRanker: SoundSuggestionRanker,
    private val config: SuggestionConfig = SuggestionConfig(),
    private val computeOn: CoroutineContext = Dispatchers.Default,
) {
    private class Scores(
        val songs: Map<SongId, Double>,
        val artists: Map<ArtistId, Double>,
    )

    private class Inputs(
        val members: List<Song>,
        val dismissed: Set<SongId>,
        val library: List<Song>,
    )

    fun observe(
        id: PlaylistId,
        place: SuggestionPlace,
    ): Flow<List<Song>> =
        flow {
            val scores = readScores()
            val known = HashMap<SongId, SongArtists>()
            val minimum = minimum(place)
            val sound = readSpace()?.let(soundRanker::over)
            emitAll(inputs(id).map { suggest(it, scores, known, sound, minimum) })
        }.distinctUntilChanged().flowOn(computeOn)

    private fun inputs(id: PlaylistId): Flow<Inputs> =
        combine(playlists.observeSongs(id), dismissals.observe(id), library.observeSongs()) { members, dismissed, all ->
            Inputs(members, dismissed, all)
        }

    private fun minimum(place: SuggestionPlace): Int =
        when (place) {
            SuggestionPlace.PLAYLIST_PAGE -> config.minSongsOnPage
            SuggestionPlace.NEW_PLAYLIST_PICKER -> config.minSongsInPicker
        }

    private suspend fun readScores(): Scores =
        Scores(
            songs = board.observeRanked().first().associate { it.songId to it.score },
            artists = board.observeArtistRanked().first().associate { it.artistId to it.score },
        )

    private suspend fun readSpace(): SoundSpace? =
        try {
            vectors.space()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught") ignored: Exception,
        ) {
            null
        }

    private suspend fun suggest(
        inputs: Inputs,
        scores: Scores,
        known: MutableMap<SongId, SongArtists>,
        sound: SoundSuggestionRanker.Run?,
        minimum: Int,
    ): List<Song> {
        if (inputs.members.size < minimum) return emptyList()
        known += artists.artistsOf(inputs.library.map { it.id }.filter { it !in known })
        val taken = inputs.members.mapTo(HashSet()) { it.id } + inputs.dismissed
        val context =
            SuggestionContext(
                members = inputs.members,
                dismissed = inputs.library.filter { it.id in inputs.dismissed },
                artists = known,
                songScores = scores.songs,
                artistScores = scores.artists,
            )
        val refused = refusedArtists(context)
        val candidates = inputs.library.filter { it.id !in taken && it.artistId !in refused }
        val knownKeys = (inputs.members + context.dismissed).mapTo(HashSet()) { it.duplicateKey() }
        return places(
            bySound = sound?.rank(inputs.members, context.dismissed, candidates, scores.artists).orEmpty(),
            byLink = ranker.rank(candidates, context, candidates.size).filter { it.duplicateKey() !in knownKeys },
        )
    }

    private fun refusedArtists(context: SuggestionContext): Set<ArtistId> =
        context.dismissedMainArtists
            .filter { (artist, dismissed) ->
                dismissed >= config.dismissed.refusedAfter && dismissed > (context.memberMainArtists[artist] ?: 0)
            }.keys

    private fun places(
        bySound: List<Song>,
        byLink: List<Song>,
    ): List<Song> {
        val used = HashSet<ArtistId>()

        fun take(
            from: List<Song>,
            count: Int,
        ) = from
            .asSequence()
            .filter { used.add(it.artistId) }
            .take(count)
            .toList()

        val sound = take(bySound, minOf(config.sound.places, config.size))
        val linked = take(byLink, config.size - sound.size)
        val more = take(bySound, config.size - sound.size - linked.size)
        return sound + more + linked
    }
}
