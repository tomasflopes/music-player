package dev.tomasflopes.musicplayer.core.sync

enum class ScanRequest { START, QUEUE_ONE_MORE, NOTHING }

/** A scan requested while one runs queues exactly one more, so no change is lost (ADR 0124). */
object ScanRequestRule {
    fun decide(
        running: Boolean,
        waiting: Boolean,
    ): ScanRequest =
        when {
            waiting -> ScanRequest.NOTHING
            running -> ScanRequest.QUEUE_ONE_MORE
            else -> ScanRequest.START
        }
}
