package dev.tomasflopes.musicplayer.ui.home

import androidx.compose.runtime.Composable

interface HomeSection {
    val id: String

    val order: Int

    @Composable
    fun Content(onNavigate: (String) -> Unit)
}
