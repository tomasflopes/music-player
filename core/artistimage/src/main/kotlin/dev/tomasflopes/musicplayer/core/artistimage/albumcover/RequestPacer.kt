package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RequestPacer(
    private val time: TimeSource,
    private val maxRequests: Int = 25,
    private val windowMs: Long = 5_000,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) {
    private val mutex = Mutex()
    private val sent = ArrayDeque<Long>()

    suspend fun awaitTurn() =
        mutex.withLock {
            while (true) {
                val now = time.nowMs()
                while (sent.isNotEmpty() && now - sent.first() >= windowMs) sent.removeFirst()
                if (sent.size < maxRequests) break
                wait(sent.first() + windowMs - now)
            }
            sent.addLast(time.nowMs())
        }
}
