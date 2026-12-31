package dev.tomasflopes.musicplayer.core.sync

enum class ScanRequest { START, QUEUE_ONE_MORE, NOTHING }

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
