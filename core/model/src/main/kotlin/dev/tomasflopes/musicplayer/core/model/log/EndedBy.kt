package dev.tomasflopes.musicplayer.core.model.log

enum class EndedBy(
    val wire: String,
) {
    COMPLETED("completed"),
    SKIPPED("skipped"),
    STOPPED("stopped"),
    ;

    companion object {
        fun fromWire(wire: String): EndedBy = entries.first { it.wire == wire }
    }
}
