package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.SmartShuffleConfig
import dev.tomasflopes.musicplayer.core.taste.lists.Candidate
import dev.tomasflopes.musicplayer.core.taste.lists.RadioBatchBuilder
import dev.tomasflopes.musicplayer.core.taste.lists.candidatesOf
import dev.tomasflopes.musicplayer.core.taste.lists.outsideBand
import dev.tomasflopes.musicplayer.core.taste.shuffle.BatchOrdering
import kotlin.random.Random

class MixEngine(
    private val config: MixConfig = MixConfig(),
    private val query: MixQuery = AnchorQuery(config),
    private val ordering: BatchOrdering = BatchOrdering.smart(SmartShuffleConfig(config.artistGap)),
) {
    val batchSize: Int get() = config.batchSize

    @Suppress("LongParameterList") // each input of the pick is its own parameter
    fun pick(
        seeds: List<MixSeed>,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        learning: MixLearning,
        anchorLibrary: List<Song> = library,
    ): List<Song> =
        build(seeds, library, space, recentlyPlayed, random, learning, opening = true, anchorLibrary = anchorLibrary)

    @Suppress("LongParameterList") // each input of the pick is its own parameter
    fun refill(
        seeds: List<MixSeed>,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        exclude: Collection<Song>,
        precedingArtists: List<ArtistId>,
        learning: MixLearning,
        level: Double? = null,
        anchorLibrary: List<Song> = library,
    ): List<Song> =
        build(
            seeds,
            library,
            space,
            recentlyPlayed,
            random,
            learning,
            false,
            exclude,
            precedingArtists,
            level,
            anchorLibrary,
        )

    @Suppress("LongParameterList") // each input of the pick is its own parameter
    private fun build(
        seeds: List<MixSeed>,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        learning: MixLearning,
        opening: Boolean,
        exclude: Collection<Song> = emptyList(),
        precedingArtists: List<ArtistId> = emptyList(),
        level: Double? = null,
        anchorLibrary: List<Song> = library,
    ): List<Song> {
        val (ranking, targets) = rankingFor(seeds, anchorLibrary, space, learning.liked) ?: return emptyList()
        val candidates = candidatesOf(library, space) { it.id !in learning.banned }
        val first = if (opening) MixOpening.of(seeds, candidates, space, config.openingPerArtist) else emptyList()
        val keyOf = { candidate: Candidate ->
            val repeat = if (candidate.song.id in learning.playedInMix) config.mixRepeatPenalty else 0.0
            ranking.keyOf(candidate.row) + repeat
        }
        val builder = RadioBatchBuilder(config.builderConfig(config.explorationShareFor(learning.informativeRows)))
        val batch =
            builder.build(
                first,
                candidates,
                keyOf,
                recentlyPlayed,
                random,
                exclude,
                precedingArtists,
                isOutside = outsideBand(space, level, targets, config.loudnessTolerance),
            )
        return if (config.shuffleBatch) ordering.order(batch, precedingArtists, random) else batch
    }

    private fun rankingFor(
        seeds: List<MixSeed>,
        library: List<Song>,
        space: SoundSpace,
        liked: List<SongId>,
    ): Pair<MixRanking, List<Double>>? {
        val seedAnchors = MixAnchors.of(seeds, library, space)
        val seedRanking = query.ranking(space, seedAnchors.map { it.point }) ?: return null
        val likedAnchors = likedAnchors(liked, library, space, seedRanking)
        val anchors = seedAnchors + likedAnchors
        val ranking = if (likedAnchors.isEmpty()) seedRanking else query.ranking(space, anchors.map { it.point })
        return ranking?.let { it to anchors.mapNotNull { anchor -> anchor.level } }
    }

    private fun likedAnchors(
        liked: List<SongId>,
        library: List<Song>,
        space: SoundSpace,
        seedRanking: MixRanking,
    ): List<MixAnchor> {
        if (liked.isEmpty() || config.likedMax == 0) return emptyList()
        val inLibrary = library.mapTo(HashSet()) { it.id }
        return liked
            .asSequence()
            .filter { it in inLibrary }
            .map { space.indexOf(it.value) }
            .filter { it >= 0 && seedRanking.keyOf(it) <= config.likedGate }
            .take(config.likedMax)
            .map { MixAnchors.of(space, it) }
            .toList()
    }
}
