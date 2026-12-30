package dev.tomasflopes.musicplayer.core.taste.config

/** The numbers behind "Save as mix" from Now playing. */
data class MixSeedConfig(
    /** A played song of the queue counts as listened to when the log has a real listen of it this recently. */
    val listenWindowMs: Long = 24 * 60 * 60 * 1000L,
) {
    init {
        require(listenWindowMs > 0) { "listenWindowMs must be above 0: $listenWindowMs" }
    }
}
