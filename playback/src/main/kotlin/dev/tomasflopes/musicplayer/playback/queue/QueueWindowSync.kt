package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.playback.PlaybackConfig

class QueueWindowSync(
    private val queue: PlayQueue,
    private val player: PlayerItems,
    private val config: PlaybackConfig,
) {
    interface PlayerItems {
        val count: Int
        val index: Int

        fun setAll(
            refs: List<SongRef>,
            startIndex: Int,
        )

        fun append(refs: List<SongRef>)

        fun removeRange(
            from: Int,
            to: Int,
        )

        fun removeFirst(count: Int)

        fun prepend(refs: List<SongRef>)
    }

    private val held = mutableListOf<SongRef>()

    fun fill() {
        val window = queue.window(config.windowBehind, config.windowAhead).map { it.ref }
        held.clear()
        held += window
        player.setAll(window, currentPosition(window.size))
    }

    fun adopt(current: SongRef) {
        held.clear()
        held += current
        onQueueEdited()
    }

    fun onQueueReplaced() = fill()

    fun onPlayerAdvanced() {
        val trim = player.index - config.windowBehind
        if (trim > 0) {
            player.removeFirst(trim)
            repeat(trim) { held.removeAt(0) }
        }
        val currentRef = queue.current?.ref
        if (held.getOrNull(player.index) != currentRef) return fill()
        val window = queue.window(config.windowBehind, config.windowAhead).map { it.ref }
        val position = currentPosition(window.size)
        val have = player.count - player.index - 1
        val want = window.size - position - 1
        if (want > have) append(window.takeLast(want - have))
    }

    fun onQueueEdited() {
        if (held.isEmpty()) return
        val window = queue.window(config.windowBehind, config.windowAhead).map { it.ref }
        val position = currentPosition(window.size)
        if (window.isEmpty() || held.getOrNull(player.index) != queue.current?.ref) return fill()
        if (held.take(player.index) != window.take(position)) {
            if (player.index > 0) {
                held.subList(0, player.index).clear()
                player.removeFirst(player.index)
            }
            val behind = window.take(position)
            if (behind.isNotEmpty()) {
                held.addAll(0, behind)
                player.prepend(behind)
            }
        }
        replaceTail()
    }

    fun onQueueReordered() = replaceTail()

    fun onItemFailed(ref: SongRef): Boolean {
        val entries = queue.snapshot().entries
        val failed = entries.withIndex().firstOrNull { it.index >= queue.index && it.value.ref == ref }?.index
        return when {
            failed == null -> true
            failed != queue.index -> {
                queue.removeAt(failed)
                replaceTail()
                true
            }
            queue.next() == null -> false
            else -> {
                queue.removeAt(failed)
                fill()
                true
            }
        }
    }

    private fun replaceTail() {
        val window = queue.window(config.windowBehind, config.windowAhead).map { it.ref }
        val position = currentPosition(window.size)
        val behindKept =
            position == player.index && held.take(position) == window.take(position)
        if (window.isEmpty() || !behindKept) return fill()
        if (player.count > position + 1) removeRange(position + 1, player.count)
        val tail = window.drop(position + 1)
        if (tail.isNotEmpty()) append(tail)
    }

    private fun currentPosition(windowSize: Int): Int =
        if (windowSize == 0) 0 else minOf(queue.index, config.windowBehind)

    private fun append(refs: List<SongRef>) {
        held += refs
        player.append(refs)
    }

    private fun removeRange(
        from: Int,
        to: Int,
    ) {
        held.subList(from, to).clear()
        player.removeRange(from, to)
    }
}
