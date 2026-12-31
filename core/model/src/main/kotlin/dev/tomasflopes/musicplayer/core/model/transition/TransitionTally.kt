package dev.tomasflopes.musicplayer.core.model.transition

enum class FallThrough {
    NO_PROFILE,

    CONFIDENCE,

    TEMPO,

    INTRO,

    TAIL,
    OTHER,
}

class TallySnapshot(
    val techniques: Map<String, Int>,
    val fallThroughs: Map<FallThrough, Int>,
) {
    val total: Int get() = techniques.values.sum()

    val crossfades: Int get() = techniques[CROSSFADE] ?: 0

    companion object {
        const val CROSSFADE = "crossfade"
    }
}

class TransitionTally {
    private val lock = Any()
    private val techniques = linkedMapOf<String, Int>()
    private val fallThroughs = linkedMapOf<FallThrough, Int>()

    fun record(
        technique: String,
        why: FallThrough? = null,
    ) = synchronized(lock) {
        techniques.merge(technique, 1, Int::plus)
        if (technique == TallySnapshot.CROSSFADE) fallThroughs.merge(why ?: FallThrough.OTHER, 1, Int::plus)
    }

    fun snapshot(): TallySnapshot = synchronized(lock) { TallySnapshot(techniques.toMap(), fallThroughs.toMap()) }

    fun reset() =
        synchronized(lock) {
            techniques.clear()
            fallThroughs.clear()
        }
}
