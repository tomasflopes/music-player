package dev.tomasflopes.musicplayer.ui.mixes

import androidx.compose.runtime.staticCompositionLocalOf
import dev.tomasflopes.musicplayer.core.model.SongId

val LocalNewMix = staticCompositionLocalOf<(List<SongId>) -> Unit> { {} }
