package dev.tomasflopes.musicplayer.debug

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.ports.LibraryScanController
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.playback.PlaybackController

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TestGraph {
    fun settings(): SettingsRepository

    fun scanner(): LibraryScanController

    fun songs(): SongReader

    fun playback(): PlaybackController

    fun db(): MusicDatabase
}
