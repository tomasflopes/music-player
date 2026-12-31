package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.mix.AnchorQuery
import dev.tomasflopes.musicplayer.core.taste.mix.MixQuery
import dev.tomasflopes.musicplayer.core.taste.mix.MixRanking
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.tanh
import kotlin.random.Random

class SoundAwareDiscoverPolicy(
    private val config: DiscoverConfig = DiscoverConfig(),
    private val fallback: DiscoverRule = DiscoverPolicy(config),
    private val query: MixQuery = AnchorQuery(MixConfig(densityRank = config.densityRank)),
) : DiscoverRule {
    private val neutralAffinity = exp(-config.neutralKey)

    override fun pick(
        input: DiscoverInput,
        random: Random,
    ): List<Song> {
        val space = input.space
        val anchors = space?.let { DiscoverAnchors.choose(input.songScores, input.library, it, config) }.orEmpty()
        val ranking = space?.let { rankingOver(it, anchors) }
        return if (space == null || ranking == null) {
            fallback.pick(input, random)
        } else {
            soundAware(input, keys(space, anchors, ranking), random)
        }
    }

    private fun rankingOver(
        space: SoundSpace,
        anchors: List<Anchor>,
    ): MixRanking? = query.ranking(space, anchors.map { it.point })

    private fun keys(
        space: SoundSpace,
        anchors: List<Anchor>,
        shared: MixRanking,
    ): (Song) -> Double? {
        val anchored = anchors.mapTo(HashSet()) { it.copyKey }
        return { song ->
            val row = space.indexOf(song.id.value)
            val own = song.duplicateKey()
            val ranking = if (own in anchored) rankingOver(space, anchors.filter { it.copyKey != own }) else shared
            if (row >= 0) ranking?.keyOf(row) else null
        }
    }

    private fun soundAware(
        input: DiscoverInput,
        keyOf: (Song) -> Double?,
        random: Random,
    ): List<Song> {
        val salt = random.nextLong()
        val scored =
            input.library.unheard(input.heard).map { song ->
                val key = keyOf(song)
                Scored(song, key, rank(song, key, input.artistScores, salt))
            }
        val ranked = scored.sortedWith(compareByDescending<Scored> { it.rank }.thenBy { it.song.id.value })
        return assemble(ranked, salt).spreadByArtist(config.artistGap)
    }

    private class Scored(
        val song: Song,
        val key: Double?,
        val rank: Double,
    )

    private fun rank(
        song: Song,
        key: Double?,
        artistScores: Map<ArtistId, Double>,
        salt: Long,
    ): Double {
        val taste = tanh((artistScores[song.artistId] ?: 0.0) / config.tasteScale)
        val sound = if (key == null) 0.0 else exp(-key) - neutralAffinity
        return config.artistWeight * taste + config.soundWeight * sound +
            config.soundRandomWeight * seededUnit(salt, song.id.value)
    }

    private fun assemble(
        ranked: List<Scored>,
        salt: Long,
    ): List<Song> {
        val picker = CapPicker(config.maxPerArtist)
        val exploreWanted = (config.size * config.explorationShare).roundToInt().coerceIn(0, config.size)
        val best = picker.take(ranked, config.size - exploreWanted)
        val band =
            ranked
                .filter { it.key != null }
                .sortedWith(compareBy<Scored> { it.key }.thenBy { it.song.id.value })
                .take(config.explorationBand)
                .sortedBy { seededUnit(salt xor EXPLORATION_SALT, it.song.id.value) }
        val exploration = picker.take(band, exploreWanted)
        val topUp = picker.take(ranked, config.size - best.size - exploration.size)
        return interleaveEvenly(best + topUp, exploration)
    }

    private class CapPicker(
        private val maxPerArtist: Int,
    ) {
        private val perArtist = HashMap<ArtistId, Int>()
        private val chosen = HashSet<SongId>()

        fun take(
            from: List<Scored>,
            limit: Int,
        ): List<Song> {
            val taken = ArrayList<Song>()
            for (candidate in from) {
                if (taken.size >= limit) break
                if (fits(candidate.song)) {
                    keep(candidate.song)
                    taken += candidate.song
                }
            }
            return taken
        }

        private fun fits(song: Song): Boolean =
            song.id !in chosen && perArtist.getOrDefault(song.artistId, 0) < maxPerArtist

        private fun keep(song: Song) {
            chosen += song.id
            perArtist[song.artistId] = perArtist.getOrDefault(song.artistId, 0) + 1
        }
    }

    private companion object {
        const val EXPLORATION_SALT = 0x5DEECE66DL
    }
}
