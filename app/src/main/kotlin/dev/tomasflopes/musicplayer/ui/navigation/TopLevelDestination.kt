package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The bottom tabs, in order; Search is last, at the right edge (Stats holds Wrapped, ADR 0091). The tab showing
 * gets its filled icon, the others the outlined one. Routes carry no
 * arguments yet; the first detail route (album, artist) brings typed routes with it.
 */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    LIBRARY("library", "Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    STATS("stats", "Stats", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    SEARCH("search", "Search", Icons.Filled.Search, Icons.Outlined.Search),
}
