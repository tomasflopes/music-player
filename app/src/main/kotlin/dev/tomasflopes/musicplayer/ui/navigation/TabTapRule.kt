package dev.tomasflopes.musicplayer.ui.navigation

/** What a tap on a bottom tab does (ADR 0114). */
enum class TabTap {
    /** Another tab: switch to it, keeping each tab's saved state. */
    SWITCH,

    /** The tab already showing, on a page opened from it: back to the tab's first screen. */
    POP_TO_ROOT,

    /** Search, already on its first screen: open the keyboard again. */
    REFOCUS_SEARCH,

    /** Stats, already on its first screen: back to the current month, at the top. */
    RESET_STATS,

    /** Any other tab, already on its first screen. */
    NOTHING,
}

/**
 * [routes] are the back stack's routes, oldest first (or the tabs on it followed by the current route). The tab that
 * owns the screen showing is the last tab in them: pages (album, artist, playlist, Settings)
 * sit above the tab they were opened from. Pure, so the shell's tab logic is unit tested.
 */
object TabTapRule {
    fun ownerTab(routes: List<String?>): TopLevelDestination? =
        routes.asReversed().firstNotNullOfOrNull { route ->
            TopLevelDestination.entries.firstOrNull { it.route == route }
        }

    fun onTap(
        tapped: TopLevelDestination,
        routes: List<String?>,
    ): TabTap =
        when {
            ownerTab(routes) != tapped -> TabTap.SWITCH
            routes.lastOrNull() != tapped.route -> TabTap.POP_TO_ROOT
            tapped == TopLevelDestination.SEARCH -> TabTap.REFOCUS_SEARCH
            tapped == TopLevelDestination.STATS -> TabTap.RESET_STATS
            else -> TabTap.NOTHING
        }
}
