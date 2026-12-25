package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class InMemoryReviewStore : ReviewStore {
    private val rows = MutableStateFlow<Map<String, ReviewItem>>(emptyMap())

    override fun observe() = rows.map { all -> all.values.sortedBy { it.path } }

    override suspend fun kept() = paths(kept = true)

    override suspend fun pending() = paths(kept = false)

    private fun paths(kept: Boolean) =
        rows.value.values
            .filter { it.kept == kept }
            .mapTo(HashSet()) { it.path }

    override suspend fun replacePending(
        paths: List<String>,
        now: Long,
    ) = rows.update { old ->
        val kept = old.filterValues { it.kept }
        kept + paths.filterNot { it in kept }.associateWith { ReviewItem(it, false, old[it]?.markedAt ?: now) }
    }

    override suspend fun keep(paths: List<String>) =
        rows.update { old -> old + paths.associateWith { ReviewItem(it, true, 0) } }

    override suspend fun reopen(paths: List<String>) =
        rows.update { old -> old + paths.mapNotNull { old[it] }.associate { it.path to it.copy(kept = false) } }

    override suspend fun forget(paths: List<String>) = rows.update { it - paths.toSet() }
}
