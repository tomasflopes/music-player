package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song

internal fun List<Song>.cappedPerArtist(
    maxPerArtist: Int,
    limit: Int,
): List<Song> {
    val perArtist = HashMap<ArtistId, Int>()
    val kept = ArrayList<Song>(minOf(size, limit))
    for (song in this) {
        if (kept.size >= limit) break
        val count = perArtist.getOrDefault(song.artistId, 0)
        if (count < maxPerArtist) {
            perArtist[song.artistId] = count + 1
            kept += song
        }
    }
    return kept
}

internal fun List<Song>.spreadByArtist(
    gap: Int,
    preceding: List<ArtistId> = emptyList(),
): List<Song> {
    if (gap == 0) return this
    val rest = toMutableList()
    val placed = ArrayList<Song>(rest.size)
    val artists = ArrayList<ArtistId>(preceding)
    val lastPlace = HashMap<ArtistId, Int>()
    artists.forEachIndexed { place, artist -> lastPlace[artist] = place }
    while (rest.isNotEmpty()) {
        val recent = artists.takeLast(gap).toHashSet()
        val free = rest.indexOfFirst { it.artistId !in recent }
        val index = if (free >= 0) free else rest.indices.minBy { lastPlace.getValue(rest[it].artistId) }
        val song = rest.removeAt(index)
        lastPlace[song.artistId] = artists.size
        artists += song.artistId
        placed += song
    }
    return placed
}

internal fun interleaveEvenly(
    nearest: List<Song>,
    exploration: List<Song>,
): List<Song> {
    val total = nearest.size + exploration.size
    val merged = ArrayList<Song>(total)
    var nearIndex = 0
    var exploreIndex = 0
    for (place in 1..total) {
        val due = exploreIndex < exploration.size && place * exploration.size >= (exploreIndex + 1) * total
        merged += if (due || nearIndex >= nearest.size) exploration[exploreIndex++] else nearest[nearIndex++]
    }
    return merged
}

private const val GOLDEN = -7_046_029_254_386_353_131L
private const val MIX_1 = -4_658_895_280_553_007_687L
private const val MIX_2 = -7_723_592_293_110_705_685L
private const val SHIFT_1 = 30
private const val SHIFT_2 = 27
private const val SHIFT_3 = 31
private const val UNIT_SHIFT = 11
private const val UNIT_SCALE = 1.0 / (1L shl 53)

internal fun seededUnit(
    salt: Long,
    id: Long,
): Double = (mix64(salt + id * GOLDEN) ushr UNIT_SHIFT) * UNIT_SCALE

internal fun mix64(value: Long): Long {
    var z = value
    z = (z xor (z ushr SHIFT_1)) * MIX_1
    z = (z xor (z ushr SHIFT_2)) * MIX_2
    return z xor (z ushr SHIFT_3)
}
