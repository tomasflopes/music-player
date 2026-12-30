package dev.tomasflopes.musicplayer.ui.navigation

import dev.tomasflopes.musicplayer.ui.navigation.TopLevelDestination.HOME
import dev.tomasflopes.musicplayer.ui.navigation.TopLevelDestination.LIBRARY
import dev.tomasflopes.musicplayer.ui.navigation.TopLevelDestination.SEARCH
import dev.tomasflopes.musicplayer.ui.navigation.TopLevelDestination.STATS
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TabTapRuleTest {
    @Test
    fun `the owner is the last tab in the stack`() {
        assertEquals(LIBRARY, TabTapRule.ownerTab(listOf(null, "home", "library", "album/1")))
        assertEquals(HOME, TabTapRule.ownerTab(listOf(null, "home", "settings")))
        assertNull(TabTapRule.ownerTab(listOf(null)))
    }

    @Test
    fun `another tab switches`() {
        assertEquals(TabTap.SWITCH, TabTapRule.onTap(STATS, listOf("home", "library", "album/1")))
        assertEquals(TabTap.SWITCH, TabTapRule.onTap(SEARCH, listOf("home")))
    }

    @Test
    fun `the tab showing, on a page opened from it, pops to its first screen`() {
        assertEquals(TabTap.POP_TO_ROOT, TabTapRule.onTap(LIBRARY, listOf("home", "library", "album/1", "artist/2")))
        assertEquals(TabTap.POP_TO_ROOT, TabTapRule.onTap(HOME, listOf("home", "settings")))
        assertEquals(TabTap.POP_TO_ROOT, TabTapRule.onTap(SEARCH, listOf("home", "search", "artist/2")))
    }

    @Test
    fun `Search on its first screen opens the keyboard again`() {
        assertEquals(TabTap.REFOCUS_SEARCH, TabTapRule.onTap(SEARCH, listOf("home", "search")))
    }

    @Test
    fun `any other tab on its first screen does nothing`() {
        assertEquals(TabTap.NOTHING, TabTapRule.onTap(HOME, listOf("home")))
        assertEquals(TabTap.RESET_STATS, TabTapRule.onTap(STATS, listOf("home", "stats")))
    }
}
