package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.runtime.IntState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.library.album.AlbumRoute
import dev.tomasflopes.musicplayer.ui.library.artist.ArtistRoute
import dev.tomasflopes.musicplayer.ui.stats.StatsScreen

/** Opens a period's story, which lies above the tabs. */
internal val LocalOpenStory = staticCompositionLocalOf<(StatsPeriod) -> Unit> { {} }

/** The Stats tab. [resetRequest] is raised by a tap on the tab while it is already showing. */
internal fun NavGraphBuilder.statsDestinations(
    navController: NavHostController,
    resetRequest: IntState,
) {
    composable(TopLevelDestination.STATS.route) {
        val openStory = LocalOpenStory.current
        StatsScreen(
            resetRequest = resetRequest,
            onOpenArtist = { navController.navigate(ArtistRoute.create(it)) },
            onOpenAlbum = { navController.navigate(AlbumRoute.create(it)) },
            onOpenStory = openStory,
        )
    }
}
