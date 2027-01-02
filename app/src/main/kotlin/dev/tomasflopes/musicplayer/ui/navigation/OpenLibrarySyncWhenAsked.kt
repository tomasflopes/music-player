package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import dev.tomasflopes.musicplayer.ui.settings.sync.LibrarySyncRoute
import dev.tomasflopes.musicplayer.ui.settings.sync.LocalLibrarySyncRequest

// Must follow Pages: the graph is set while it composes.
@Composable
internal fun OpenLibrarySyncWhenAsked(
    navController: NavHostController,
    onOpen: () -> Unit,
) {
    val request = LocalLibrarySyncRequest.current
    LaunchedEffect(request.open) {
        if (!request.open) return@LaunchedEffect
        onOpen()
        navController.navigate(LibrarySyncRoute.ROUTE) { launchSingleTop = true }
        request.open = false
    }
}
