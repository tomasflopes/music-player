package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.core.artistimage.ArtistPhotoMode
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DaysWindow

data class SettingsUiState(
    val musicFolder: String?,
    val recentlyAdded: DaysWindow,
    val artistPhotos: ArtistPhotoMode,
)
