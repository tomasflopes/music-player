package dev.tomasflopes.musicplayer.ui.mixes

import androidx.compose.runtime.staticCompositionLocalOf
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed

val LocalNewMix = staticCompositionLocalOf<(List<MixSeed>) -> Unit> { {} }
