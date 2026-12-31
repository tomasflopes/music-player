package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.LoudnessBand

internal inline fun candidatesOf(
    library: List<Song>,
    space: SoundSpace,
    accept: (Song) -> Boolean = { true },
): List<Candidate> =
    library.mapNotNull { song ->
        val row = space.indexOf(song.id.value)
        if (row < 0 || !accept(song)) null else Candidate(song, row)
    }

internal fun outsideBand(
    space: SoundSpace,
    level: Double?,
    fallback: List<Double>,
    tolerance: Double?,
): (Candidate) -> Boolean {
    val band = LoudnessBand(space, level?.let(::listOf) ?: fallback, tolerance)
    return { !band.contains(it.row) }
}
