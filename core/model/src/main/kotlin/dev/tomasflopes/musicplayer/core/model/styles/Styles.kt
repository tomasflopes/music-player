package dev.tomasflopes.musicplayer.core.model.styles

import dev.tomasflopes.musicplayer.core.model.SongId
import kotlinx.coroutines.flow.Flow

data class Style(
    val id: Int,
    val name: String,
)

data class SongStyle(
    val songId: SongId,
    val styleId: Int,
    val margin: Double,
)

data class Styles(
    val styles: List<Style>,
    val songs: List<SongStyle>,
)

interface StyleSource {
    fun observe(): Flow<Styles>

    fun observeStyles(): Flow<List<Style>>
}
