package dev.tomasflopes.musicplayer.ui.navigation

object HomeStackRule {
    fun popsToHome(
        currentRoute: String?,
        otherTabOnStack: Boolean,
    ): Boolean = currentRoute != null && currentRoute != TopLevelDestination.HOME.route && !otherTabOnStack
}
