package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import kotlin.math.roundToInt
import kotlin.random.Random

internal class Candidate(
    val song: Song,
    val row: Int,
)

internal class OwnArtistPart(
    val slots: (Int) -> Int,
    val matches: (Candidate) -> Boolean,
)

internal class RadioBatchBuilder(
    private val config: RadioConfig,
) {
    fun build(
        initial: List<Song>,
        candidates: List<Candidate>,
        distanceOf: (Candidate) -> Double,
        recentlyPlayed: Set<SongId>,
        random: Random,
        exclude: Collection<Song> = emptyList(),
        precedingArtists: List<ArtistId> = emptyList(),
        ownArtist: OwnArtistPart? = null,
        isOutside: (Candidate) -> Boolean = { false },
    ): List<Song> {
        val wanted = config.batchSize - initial.size
        val explorationWanted = (wanted * config.explorationShare).roundToInt().coerceIn(0, wanted)
        val picker = BatchPicker(initial, config.maxPerArtist, exclude)

        val ranked = rank(candidates, distanceOf, recentlyPlayed, isOutside)
        val nearest = nearestPart(picker, ranked, wanted - explorationWanted, ownArtist)
        val salt = random.nextLong()
        val band =
            ranked
                .take(config.explorationBand)
                .sortedWith(compareBy<Candidate> { isOutside(it) }.thenBy { seededUnit(salt, it.song.id.value) })
        val exploration = picker.take(band, explorationWanted)

        return (initial + interleaveEvenly(nearest, exploration)).spreadByArtist(config.artistGap, precedingArtists)
    }

    private fun nearestPart(
        picker: BatchPicker,
        ranked: List<Candidate>,
        wanted: Int,
        ownArtist: OwnArtistPart?,
    ): List<Song> {
        if (ownArtist == null) return picker.take(ranked, wanted)
        val own = picker.take(ranked.filter(ownArtist.matches), ownArtist.slots(wanted).coerceAtMost(wanted))
        val sound = picker.take(ranked, wanted - own.size)
        val position = HashMap<SongId, Int>()
        ranked.forEachIndexed { index, candidate -> position[candidate.song.id] = index }
        return (own + sound).sortedBy { position.getValue(it.id) }
    }

    private fun rank(
        candidates: List<Candidate>,
        distanceOf: (Candidate) -> Double,
        recentlyPlayed: Set<SongId>,
        isOutside: (Candidate) -> Boolean,
    ): List<Candidate> =
        candidates
            .map { candidate ->
                val penalty = if (candidate.song.id in recentlyPlayed) config.recentPenalty else 0.0
                candidate to distanceOf(candidate) + penalty
            }.sortedWith(
                compareBy<Pair<Candidate, Double>> { isOutside(it.first) }
                    .thenBy { it.second }
                    .thenBy { it.first.song.id.value },
            ).map { it.first }
}

private class BatchPicker(
    initial: List<Song>,
    private val maxPerArtist: Int,
    exclude: Collection<Song> = emptyList(),
) {
    private val perArtist = HashMap<ArtistId, Int>()
    private val keys = HashSet<String>()
    private val chosen = HashSet<SongId>()

    init {
        exclude.forEach {
            chosen += it.id
            keys += it.duplicateKey()
        }
        initial.forEach { keep(it) }
    }

    fun take(
        ranked: List<Candidate>,
        limit: Int,
    ): List<Song> {
        val taken = ArrayList<Song>(limit)
        for (candidate in ranked) {
            if (taken.size >= limit) break
            if (fits(candidate.song)) {
                keep(candidate.song)
                taken += candidate.song
            }
        }
        return taken
    }

    private fun fits(song: Song): Boolean =
        song.id !in chosen &&
            perArtist.getOrDefault(song.artistId, 0) < maxPerArtist &&
            song.duplicateKey() !in keys

    private fun keep(song: Song) {
        chosen += song.id
        keys += song.duplicateKey()
        perArtist[song.artistId] = perArtist.getOrDefault(song.artistId, 0) + 1
    }
}
