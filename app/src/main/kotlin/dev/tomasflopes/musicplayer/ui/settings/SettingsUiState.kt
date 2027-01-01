package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DaysWindow

data class SettingsUiState(
    val musicFolder: String?,
    val recentlyAdded: DaysWindow,
    val artistPhotos: OnlineMode,
    val albumCovers: OnlineMode = OnlineMode.DEFAULT,
    val albumCoverStatus: String? = null,
)
