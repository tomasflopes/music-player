package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId

internal class QueueLayout(
    private val playedCount: Int,
) {
    val headerIndex: Int get() = if (playedCount > 0) 1 + playedCount else 0

    val upNextHeaderIndex: Int get() = headerIndex + 1
}

internal fun copiesAfter(songs: List<Song>): List<Int> {
    val seen = mutableMapOf<SongId, Int>()
    return songs.asReversed().map { seen.merge(it.id, 1, Int::plus)!! - 1 }.asReversed()
}

internal class HeaderScroll {
    private var last: SongId? = null

    fun shouldScrollTo(current: SongId): Boolean {
        val previous = last
        last = current
        return previous != null && previous != current
    }
}

// Without this, a drag reaching the end of the list moves the sheet and can dismiss it.
internal class KeepScrollInList : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = available

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = available
}
