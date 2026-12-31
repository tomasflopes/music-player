package dev.tomasflopes.musicplayer.core.model.ports

import kotlinx.coroutines.flow.Flow

interface LibraryChanges {
    fun observe(): Flow<Unit>
}
