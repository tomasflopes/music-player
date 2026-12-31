package dev.tomasflopes.musicplayer.core.model.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface DynamicListProvider {
    val id: String
    val title: String

    val order: Int

    val playSource: PlaySource

    val showWhenEmpty: Boolean get() = true

    val showsPlaces: Boolean get() = false

    val helperOrder: Int? get() = null

    fun songs(): Flow<List<Song>>

    fun windowDays(): Flow<Int?> = flowOf(null)

    fun hold(): AutoCloseable = AutoCloseable {}
}
