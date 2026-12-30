package dev.tomasflopes.musicplayer.ui.mixes

import androidx.compose.runtime.staticCompositionLocalOf
import dev.tomasflopes.musicplayer.core.model.SongId

/**
 * Opens the new-mix editor filled with these songs. The shell provides it, so the selection bar of every screen and
 * the Now playing sheet (which is outside the navigation graph) need no callback of their own.
 */
val LocalNewMix = staticCompositionLocalOf<(List<SongId>) -> Unit> { {} }
