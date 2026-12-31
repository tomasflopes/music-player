package dev.tomasflopes.musicplayer.ui.navigation

import androidx.navigation.NavHostController

internal fun NavHostController.tabRoutesOnStack(): List<String> =
    TopLevelDestination.entries
        .filter { tab -> runCatching { getBackStackEntry(tab.route) }.isSuccess }
        .map { it.route }

internal fun NavHostController.otherTabOnStack(): Boolean =
    tabRoutesOnStack().any { it != TopLevelDestination.HOME.route }
