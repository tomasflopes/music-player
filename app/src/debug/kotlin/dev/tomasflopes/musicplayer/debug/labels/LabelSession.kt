package dev.tomasflopes.musicplayer.debug.labels

/** One item of a session with its answer. [path] and [size] are how the server finds the file. */
data class LabelItem(
    val songId: Long,
    val path: String,
    val size: Long,
    val clipStartMs: Long,
    val repeat: Boolean,
    val test: Boolean,
    val energy: Int? = null,
    val mood: Int? = null,
    val skipped: Boolean = false,
    val answeredAtMs: Long? = null,
) {
    val rated: Boolean get() = energy != null && mood != null

    /** Rated or skipped: it goes into the export. */
    val done: Boolean get() = rated || skipped
}

/** The whole session: the items in their order and [cursor], the item on screen (`items.size` when all are done). */
data class LabelSession(
    val createdAtMs: Long,
    val seed: Long,
    val profilerVersion: Int,
    val items: List<LabelItem>,
    val cursor: Int = 0,
) {
    val current: LabelItem? get() = items.getOrNull(cursor)

    fun rateEnergy(
        value: Int,
        now: Long,
    ) = answer { it.copy(energy = value.checked(), skipped = false, answeredAtMs = now) }

    fun rateMood(
        value: Int,
        now: Long,
    ) = answer { it.copy(mood = value.checked(), skipped = false, answeredAtMs = now) }

    fun skip(now: Long) =
        answer { it.copy(energy = null, mood = null, skipped = true, answeredAtMs = now) }.copy(
            cursor = (cursor + 1).coerceAtMost(items.size),
        )

    /** The item after this one; stays while this one lacks a rating. */
    fun next() = if (current?.rated == true) copy(cursor = cursor + 1) else this

    fun back() = copy(cursor = (cursor - 1).coerceAtLeast(0))

    private fun answer(change: (LabelItem) -> LabelItem): LabelSession {
        val item = current ?: return this
        return copy(items = items.toMutableList().also { it[cursor] = change(item) })
    }

    private fun Int.checked(): Int {
        require(this in LabelConfig.LOWEST..LabelConfig.HIGHEST) { "Rating out of range: $this" }
        return this
    }
}
