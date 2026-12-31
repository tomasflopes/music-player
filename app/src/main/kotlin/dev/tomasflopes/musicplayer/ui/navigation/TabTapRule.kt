package dev.tomasflopes.musicplayer.ui.navigation

enum class TabTap {
    SWITCH,

    POP_TO_ROOT,

    REFOCUS_SEARCH,

    RESET_STATS,

    NOTHING,
}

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
