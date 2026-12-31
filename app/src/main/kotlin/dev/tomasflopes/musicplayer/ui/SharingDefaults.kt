package dev.tomasflopes.musicplayer.ui

import kotlinx.coroutines.flow.SharingStarted

internal val WhileSubscribed: SharingStarted = SharingStarted.WhileSubscribed(5_000L)
