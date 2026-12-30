package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import kotlin.math.roundToInt
import kotlin.random.Random

// What the song radio (ADR 0072, 0075) and the artist radio (ADR 0075) share once they know their query: how to rank
// candidates, draw exploration from the band, apply the shape rules and spread. Pure Kotlin, internal to this package.

/** A song that may enter a radio batch and its row in the sound space. */
internal class Candidate(
    val song: Song,
    val row: Int,
)

/**
 * The seed's own artist inside the nearest part (ADR 0087): [slots] says how many of the nearest slots go to songs
 * that [matches], given the size of the nearest part.
 */
internal class OwnArtistPart(
    val slots: (Int) -> Int,
    val matches: (Candidate) -> Boolean,
)

/**
 * Turns candidates into one batch. [initial] songs come first and count towards the batch size and the per-artist cap
 * (the seed song of a song radio; empty for an artist radio).
 */
internal class RadioBatchBuilder(
    private val config: RadioConfig,
) {
    /**
     * @param distanceOf distance of a candidate to the radio's query point (a seed song or an artist centroid).
     * @param recentlyPlayed songs played in the last [RadioConfig.recentDays] days; they rank later but stay.
     * @param exclude songs already queued (ADR 0078): neither they nor any copy of them (same duplicate key) enter the
     *   batch, and they do not count towards the per-artist cap.
     * @param precedingArtists main artists of the songs that play right before the batch, for the artist gap.
     * @param ownArtist set for an isolated seed: some nearest slots go to the nearest songs of its own artist.
     * @param isOutside true for a candidate outside the loudness band (ADR 0139): it ranks after every inside one,
     *   in the nearest part and in the exploration draw, so it enters only when the inside songs run out.
     */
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

    /** The nearest [wanted] songs; an [ownArtist] takes its slots first and the batch is back in ranked order. */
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

/** Holds what the batch has so far, so both parts share one per-artist cap and one duplicate rule. */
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

    /** The first [limit] songs of [ranked] that fit, in that order. */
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
