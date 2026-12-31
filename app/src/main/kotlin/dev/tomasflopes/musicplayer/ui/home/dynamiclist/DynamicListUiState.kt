package dev.tomasflopes.musicplayer.ui.home.dynamiclist

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.ui.components.songCountLabel

enum class DaysError { NOT_A_NUMBER, OUT_OF_RANGE }

data class DaysWindow(
    val days: Int,
    val quickOptions: List<Int>,
    val range: IntRange,
    val error: DaysError?,
)

sealed interface DynamicListUiState {
    data object Loading : DynamicListUiState

    data object NotFound : DynamicListUiState

    data class Ready(
        val title: String,
        val songs: List<Song>,
        val playSource: PlaySource,
        val windowDays: Int?,
        val showsPlaces: Boolean = false,
    ) : DynamicListUiState {
        val subtitle: String
            get() =
                songCountLabel(songs.size) +
                    windowDays?.let { ", " + daysLabel(it).replaceFirstChar(Char::lowercase) }.orEmpty()
    }
}
