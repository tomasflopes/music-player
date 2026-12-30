package dev.tomasflopes.musicplayer.debug.labels

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import kotlin.random.Random

/** [songs] random points, ids from 1. */
fun randomSpace(
    songs: Int,
    dim: Int = 7,
    seed: Int = 1,
): SoundSpace {
    val random = Random(seed)
    return SoundSpace(LongArray(songs) { it + 1L }, dim, FloatArray(songs * dim) { random.nextFloat() })
}

fun testSession(songs: Int = 60): LabelSession {
    val items =
        SessionOrder.of((1L..songs).toList(), seed = 3).map {
            LabelItem(it.songId, "Folder/Invented ${it.songId}.mp3", 1_000 + it.songId, 5_000, it.repeat, it.test)
        }
    return LabelSession(createdAtMs = 100, seed = 3, profilerVersion = 1, items = items)
}
