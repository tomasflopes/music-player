package dev.tomasflopes.musicplayer.core.model.log

enum class StartedBy(
    val wire: String,
) {
    PICKED("picked"),
    AUTO("auto"),
    NAV("nav"),
    ;

    companion object {
        fun fromWire(wire: String): StartedBy = entries.first { it.wire == wire }
    }
}
