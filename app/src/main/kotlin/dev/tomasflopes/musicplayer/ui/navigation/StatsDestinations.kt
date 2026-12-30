package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.runtime.IntState
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import dev.tomasflopes.musicplayer.ui.library.album.AlbumRoute
import dev.tomasflopes.musicplayer.ui.library.artist.ArtistRoute
import dev.tomasflopes.musicplayer.ui.stats.StatsScreen

/** The Stats tab. [resetRequest] is raised by a tap on the tab while it is already showing. */
internal fun NavGraphBuilder.statsDestinations(
    navController: NavHostController,
    resetRequest: IntState,
) {
    composable(TopLevelDestination.STATS.route) {
        StatsScreen(
            resetRequest = resetRequest,
            onOpenArtist = { navController.navigate(ArtistRoute.create(it)) },
            onOpenAlbum = { navController.navigate(AlbumRoute.create(it)) },
        )
    }
}
