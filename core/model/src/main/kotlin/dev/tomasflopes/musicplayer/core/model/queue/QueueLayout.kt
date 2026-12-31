package dev.tomasflopes.musicplayer.core.model.queue

import dev.tomasflopes.musicplayer.core.model.SongId

data class QueueSlot(
    val index: Int,
    val songId: SongId,
    val manual: Boolean,
)

data class QueueLayout(
    val played: List<QueueSlot>,
    val current: QueueSlot?,
    val upcoming: List<QueueSlot>,
) {
    val manualUpcoming: Int get() = upcoming.takeWhile { it.manual }.size
}

fun queueLayoutOf(
    window: List<QueueSlot>,
    currentIndex: Int,
    known: (SongId) -> Boolean,
): QueueLayout {
    val shown = window.filter { known(it.songId) }
    return QueueLayout(
        played = shown.filter { it.index in 0 until currentIndex },
        current = shown.firstOrNull { it.index == currentIndex },
        upcoming = shown.filter { it.index < 0 || it.index > currentIndex },
    )
}
