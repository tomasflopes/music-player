package dev.tomasflopes.musicplayer.data.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverScheduler
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverSettings

class SchedulingAlbumCoverSettings(
    private val settings: AlbumCoverSettings,
    private val scheduler: AlbumCoverScheduler,
) : AlbumCoverSettings by settings {
    override suspend fun setMode(mode: OnlineMode) {
        settings.setMode(mode)
        scheduler.settingChanged()
    }
}
