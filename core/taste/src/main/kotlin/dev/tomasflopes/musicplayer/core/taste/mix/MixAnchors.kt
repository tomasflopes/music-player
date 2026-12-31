package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.meanLevel

internal class MixAnchor(
    val point: DoubleArray,
    val level: Double?,
)

internal object MixAnchors {
    fun of(
        seeds: List<MixSeed>,
        library: List<Song>,
        space: SoundSpace,
    ): List<MixAnchor> {
        val rowsByArtist = HashMap<Long, MutableList<Int>>()
        library.forEach { song ->
            val row = space.indexOf(song.id.value)
            if (row >= 0) rowsByArtist.getOrPut(song.artistId.value) { mutableListOf() } += row
        }
        return seeds.mapNotNull { seed ->
            when (seed.kind) {
                MixSeedKind.SONG -> space.indexOf(seed.refId).takeIf { it >= 0 }?.let { of(space, it) }
                MixSeedKind.ARTIST ->
                    rowsByArtist[seed.refId]?.let { MixAnchor(space.centroid(it), space.meanLevel(it)) }
            }
        }
    }

    fun of(
        space: SoundSpace,
        row: Int,
    ): MixAnchor =
        MixAnchor(
            DoubleArray(space.dim) { d -> space.values[row * space.dim + d].toDouble() },
            space.meanLevel(listOf(row)),
        )
}
