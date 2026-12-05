package dev.tomasflopes.musicplayer.ui.navigation

import androidx.navigation.NavHostController

/**
 * The tabs in the back stack, Home first: Home is the start and at most one other tab sits on it, because switching
 * tabs pops to the start. With the current route after them this is what [TabTapRule] reads.
 */
internal fun NavHostController.tabRoutesOnStack(): List<String> =
    TopLevelDestination.entries
        .filter { tab -> runCatching { getBackStackEntry(tab.route) }.isSuccess }
        .map { it.route }

/** Whether the Library, Stats or Search tab is in the back stack (a tab other than Home was opened and not popped). */
internal fun NavHostController.otherTabOnStack(): Boolean =
    tabRoutesOnStack().any { it != TopLevelDestination.HOME.route }
