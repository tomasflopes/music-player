package dev.tomasflopes.musicplayer.core.model.log

data class SearchEvent(
    val query: String,
    val chosenType: SearchItemType,
    val chosenId: Long,
    val atEpochMs: Long,
)
