package dev.tomasflopes.musicplayer.core.search

import dev.tomasflopes.musicplayer.core.model.log.SearchItemType

data class SearchDoc(
    val type: SearchItemType,
    val id: Long,
    val display: String,
    val fields: Map<SearchField, List<String>>,
) {
    val sortKey: String by lazy(LazyThreadSafetyMode.PUBLICATION) { TextNormalizer.spaced(display) }
}
