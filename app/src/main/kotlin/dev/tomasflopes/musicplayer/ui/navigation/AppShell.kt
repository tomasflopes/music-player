package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.ui.components.UndoSnackbarHost
import dev.tomasflopes.musicplayer.ui.helper.LookingForHost
import dev.tomasflopes.musicplayer.ui.home.HomeScreen
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListRoute
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListScreen
import dev.tomasflopes.musicplayer.ui.library.LibraryScreen
import dev.tomasflopes.musicplayer.ui.library.album.AlbumRoute
import dev.tomasflopes.musicplayer.ui.library.album.AlbumScreen
import dev.tomasflopes.musicplayer.ui.library.artist.ArtistRoute
import dev.tomasflopes.musicplayer.ui.library.artist.ArtistScreen
import dev.tomasflopes.musicplayer.ui.mixes.EditMixRoute
import dev.tomasflopes.musicplayer.ui.mixes.LocalNewMix
import dev.tomasflopes.musicplayer.ui.mixes.MixEditorScreen
import dev.tomasflopes.musicplayer.ui.mixes.NewMixRoute
import dev.tomasflopes.musicplayer.ui.nowplaying.NowPlayingSheet
import dev.tomasflopes.musicplayer.ui.onboarding.FolderPromptScreen
import dev.tomasflopes.musicplayer.ui.player.MiniPlayerHost
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistPickerRoute
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistRoute
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistScreen
import dev.tomasflopes.musicplayer.ui.playlists.SongPickerScreen
import dev.tomasflopes.musicplayer.ui.search.SearchScreen
import dev.tomasflopes.musicplayer.ui.settings.SettingsRoute
import dev.tomasflopes.musicplayer.ui.settings.SettingsScreen
import dev.tomasflopes.musicplayer.ui.settings.review.ReviewScreen
import dev.tomasflopes.musicplayer.ui.settings.sync.LibrarySyncRoute
import dev.tomasflopes.musicplayer.ui.settings.sync.LibrarySyncScreen
import dev.tomasflopes.musicplayer.ui.shell.ShellState
import dev.tomasflopes.musicplayer.ui.shell.ShellViewModel

/** The app below the system bars: the folder prompt until a music folder is chosen, then the tabs. */
@Composable
fun AppShell(
    viewModel: ShellViewModel,
    onPickFolder: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The Surface gives every state the theme's background and text colour, not only the ones inside a Scaffold.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state) {
            ShellState.LOADING -> Unit
            ShellState.NEEDS_FOLDER -> FolderPromptScreen(onPickFolder)
            ShellState.READY -> Tabs(onPickFolder)
        }
    }
}

@Composable
private fun Tabs(onPickFolder: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val routes = remember(backStackEntry) { navController.tabRoutesOnStack() + backStackEntry?.destination?.route }
    // Raised when Search is opened or tapped again on its first screen; the screen opens the keyboard once per value.
    val searchFocusRequest = rememberSaveable { mutableIntStateOf(0) }
    val onSelectTab: (TopLevelDestination) -> Unit = { destination ->
        when (TabTapRule.onTap(destination, routes)) {
            TabTap.SWITCH -> {
                if (destination == TopLevelDestination.SEARCH) searchFocusRequest.intValue++
                navController.navigateToTopLevel(destination)
            }
            TabTap.POP_TO_ROOT -> navController.popBackStack(destination.route, inclusive = false)
            TabTap.REFOCUS_SEARCH -> searchFocusRequest.intValue++
            TabTap.NOTHING -> Unit
        }
    }

    // Hoisted so the shell's undo snackbar steps aside while the sheet, which covers it, shows its own.
    var nowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    val openNewMix: (List<SongId>) -> Unit = { seeds ->
        nowPlayingOpen = false
        // A new editor already open gives way to this one, so it is filled with these songs.
        navController.navigate(NewMixRoute.create(seeds)) { popUpTo(NewMixRoute.PATTERN) { inclusive = true } }
    }
    CompositionLocalProvider(LocalNewMix provides openNewMix) {
        Scaffold(
            snackbarHost = { UndoSnackbarHost(enabled = !nowPlayingOpen) },
            bottomBar = {
                BottomChrome(
                    onSelectTab,
                    TabTapRule.ownerTab(routes),
                    nowPlayingOpen,
                    onNowPlayingChange = { nowPlayingOpen = it },
                )
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = TopLevelDestination.HOME.route,
                // Consumed, so a screen that makes room for the keyboard does not count the bottom bar twice.
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            ) {
                appDestinations(navController, searchFocusRequest, onPickFolder)
            }
        }
    }
}

private fun NavGraphBuilder.appDestinations(
    navController: NavHostController,
    searchFocusRequest: IntState,
    onPickFolder: () -> Unit,
) {
    composable(TopLevelDestination.HOME.route) {
        HomeScreen(onNavigate = { route -> navController.navigate(route) })
    }
    dynamicListDestination(navController)
    composable(TopLevelDestination.LIBRARY.route) {
        LibraryScreen(
            onOpenArtist = { navController.navigate(ArtistRoute.create(it)) },
            onOpenAlbum = { navController.navigate(AlbumRoute.create(it)) },
            onNavigate = { route -> navController.navigate(route) },
        )
    }
    playlistDestinations(navController)
    mixDestinations(navController)
    searchDestination(navController, searchFocusRequest)
    statsDestinations(navController)
    composable(
        route = AlbumRoute.PATTERN,
        arguments = listOf(navArgument(AlbumRoute.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        AlbumScreen(
            albumId = AlbumId(entry.arguments?.getLong(AlbumRoute.ARG_ID) ?: 0L),
            onBack = { navController.popBackStack() },
        )
    }
    composable(
        route = ArtistRoute.PATTERN,
        arguments = listOf(navArgument(ArtistRoute.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        ArtistScreen(
            artistId = ArtistId(entry.arguments?.getLong(ArtistRoute.ARG_ID) ?: 0L),
            onBack = { navController.popBackStack() },
            onOpenAlbum = { navController.navigate(AlbumRoute.create(it)) },
        )
    }
    settingsDestination(navController, onPickFolder)
}

/** The screen of one dynamic list, opened from a Home card. */
private fun NavGraphBuilder.dynamicListDestination(navController: NavHostController) {
    composable(
        route = DynamicListRoute.PATTERN,
        arguments = listOf(navArgument(DynamicListRoute.ARG_ID) { type = NavType.StringType }),
    ) { entry ->
        DynamicListScreen(
            listId = entry.arguments?.getString(DynamicListRoute.ARG_ID).orEmpty(),
            onBack = { navController.popBackStack() },
        )
    }
}

/**
 * The mix editor: one screen for a new mix and for an existing one, opened from the "Your mixes" row on Home, and for
 * a new one filled with songs from a selection or from Now playing ([LocalNewMix]).
 */
private fun NavGraphBuilder.mixDestinations(navController: NavHostController) {
    composable(
        route = NewMixRoute.PATTERN,
        arguments = listOf(navArgument(NewMixRoute.ARG_SEEDS) { nullable = true }),
    ) {
        MixEditorScreen(mixId = null, onBack = { navController.popBackStack() })
    }
    composable(
        route = EditMixRoute.PATTERN,
        arguments = listOf(navArgument(EditMixRoute.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        MixEditorScreen(
            mixId = entry.arguments?.getLong(EditMixRoute.ARG_ID),
            onBack = { navController.popBackStack() },
        )
    }
}

/** The playlist page and its song picker, both opened from Home, Library or a new playlist. */
private fun NavGraphBuilder.playlistDestinations(navController: NavHostController) {
    composable(
        route = PlaylistRoute.PATTERN,
        arguments = listOf(navArgument(PlaylistRoute.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        val id = PlaylistId(entry.arguments?.getLong(PlaylistRoute.ARG_ID) ?: 0L)
        PlaylistScreen(
            playlistId = id,
            onBack = { navController.popBackStack() },
            onDeleted = { navController.popBackStack() },
            onAddSongs = { navController.navigate(PlaylistPickerRoute.create(id)) },
        )
    }
    composable(
        route = PlaylistPickerRoute.PATTERN,
        arguments = listOf(navArgument(PlaylistPickerRoute.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        SongPickerScreen(
            playlistId = PlaylistId(entry.arguments?.getLong(PlaylistPickerRoute.ARG_ID) ?: 0L),
            onBack = { navController.popBackStack() },
        )
    }
}

/**
 * The Search tab; its keyboard opens after the tab's enter animation, once per [focusRequest] value. The graph is
 * built once and remembered, so the value is passed as state and read inside the screen, never captured here.
 */
private fun NavGraphBuilder.searchDestination(
    navController: NavHostController,
    focusRequest: IntState,
) {
    composable(TopLevelDestination.SEARCH.route) {
        SearchScreen(
            onOpenArtist = { navController.navigate(ArtistRoute.create(it)) },
            onOpenAlbum = { navController.navigate(AlbumRoute.create(it)) },
            focusRequest = focusRequest.intValue,
            transition = transition,
        )
    }
}

/** Settings is a page opened from Home's gear, not a tab; the folder picker is the shell's own (ADR 0016). */
private fun NavGraphBuilder.settingsDestination(
    navController: NavHostController,
    onPickFolder: () -> Unit,
) {
    composable(SettingsRoute.ROUTE) {
        SettingsScreen(
            onBack = { navController.popBackStack() },
            onPickFolder = onPickFolder,
            onNavigate = { navController.navigate(it) },
        )
    }
    composable(LibrarySyncRoute.ROUTE) {
        LibrarySyncScreen(
            onBack = { navController.popBackStack() },
            onOpenReview = { navController.navigate(LibrarySyncRoute.REVIEW) },
        )
    }
    composable(LibrarySyncRoute.REVIEW) {
        ReviewScreen(onBack = { navController.popBackStack() })
    }
}

/**
 * The mini-player sits directly above the tab bar, on every tab; tapping it opens the Now Playing sheet. The tab
 * that owns the screen showing stays selected on the pages opened from it (ADR 0114).
 */
@Composable
private fun BottomChrome(
    onSelectTab: (TopLevelDestination) -> Unit,
    current: TopLevelDestination?,
    nowPlayingOpen: Boolean,
    onNowPlayingChange: (Boolean) -> Unit,
) {
    if (nowPlayingOpen) {
        NowPlayingSheet(onDismiss = { onNowPlayingChange(false) })
    }
    Column {
        // Above the mini-player: it takes its room from the page, so no button of the player moves.
        LookingForHost()
        MiniPlayerHost(onOpen = { onNowPlayingChange(true) })
        NavigationBar {
            TopLevelDestination.entries.forEach { destination ->
                NavigationBarItem(
                    selected = destination == current,
                    onClick = { onSelectTab(destination) },
                    icon = {
                        val icon = if (destination == current) destination.selectedIcon else destination.unselectedIcon
                        Icon(icon, contentDescription = null)
                    },
                    label = { Text(destination.label) },
                    // The default selected label is the theme's brown secondary, too dark to read on the bar.
                    colors =
                        NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

/**
 * Switching tabs keeps each tab's state and never stacks copies of the same tab. Selecting Home from a page opened
 * from Home (Settings, a list, a playlist) pops to Home; restoring the saved state would bring the page back.
 */
private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    val insideHome = HomeStackRule.popsToHome(currentDestination?.route, otherTabOnStack())
    if (destination == TopLevelDestination.HOME && insideHome) {
        popBackStack(destination.route, inclusive = false)
        return
    }
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
