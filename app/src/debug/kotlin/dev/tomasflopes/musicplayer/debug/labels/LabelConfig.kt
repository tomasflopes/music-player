package dev.tomasflopes.musicplayer.debug.labels

/** The numbers of the label screen (ADR 0148). */
object LabelConfig {
    const val SONGS = 60
    const val REPEATS = 10

    /** A repeat comes at least this many items after the first time of its song. */
    const val REPEAT_DISTANCE = 15
    const val TEST_SONGS = 20
    const val KMEANS_ROUNDS = 20
    const val MAX_PER_ARTIST = 2
    const val CLIP_MS = 20_000L

    /** Where the clip starts, as a share of the song, when its profile gives no intro end and outro start. */
    const val FALLBACK_START = 0.4
    const val LOWEST = 1
    const val HIGHEST = 5
}
