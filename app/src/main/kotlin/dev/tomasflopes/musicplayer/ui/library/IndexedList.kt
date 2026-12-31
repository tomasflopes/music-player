package dev.tomasflopes.musicplayer.ui.library

import dev.tomasflopes.musicplayer.core.model.Section
import dev.tomasflopes.musicplayer.core.model.SectionIndexer
import dev.tomasflopes.musicplayer.core.model.SortKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class IndexedList<T>(
    val items: List<T>,
    val sections: List<Section>,
)

internal fun <T> Flow<List<T>>.indexed(sortText: (T) -> String): Flow<IndexedList<T>> =
    map { items -> IndexedList(items, SectionIndexer.sections(items.map { SortKey.of(sortText(it)) })) }
        .flowOn(Dispatchers.Default)
