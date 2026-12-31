package dev.tomasflopes.musicplayer.core.model.ports

import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import kotlinx.coroutines.flow.Flow

data class MusicRoot(
    val treeUri: String,
    val volumeName: String,
    val relativePath: String,
)

interface SettingsRepository {
    val musicRoot: Flow<MusicRoot?>
    val recentlyAddedDays: Flow<Int>

    val crossfade: Flow<CrossfadeSettings>

    val extendSingleSongs: Flow<Boolean>

    suspend fun setMusicRoot(root: MusicRoot)

    suspend fun setRecentlyAddedDays(days: Int)

    suspend fun setCrossfade(settings: CrossfadeSettings)

    suspend fun setExtendSingleSongs(on: Boolean)
}
