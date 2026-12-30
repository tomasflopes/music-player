package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.helper.LookingForHost
import dev.tomasflopes.musicplayer.ui.nowplaying.NowPlayingSheet
import dev.tomasflopes.musicplayer.ui.player.MiniPlayerHost

/**
 * The mini-player sits directly above the tab bar, on every tab; tapping it opens the Now Playing sheet. The tab
 * that owns the screen showing stays selected on the pages opened from it (ADR 0114).
 */
@Composable
internal fun BottomChrome(
    onSelectTab: (TopLevelDestination) -> Unit,
    current: TopLevelDestination?,
    nowPlayingOpen: Boolean,
    onNowPlayingChange: (Boolean) -> Unit,
) {
    if (nowPlayingOpen) {
        NowPlayingSheet(onDismiss = { onNowPlayingChange(false) })
    }
    val background = MaterialTheme.colorScheme.background
    Column(Modifier.fadeAbove(background).background(background)) {
        // Above the mini-player: it takes its room from the page, so no button of the player moves.
        LookingForHost()
        MiniPlayerHost(onOpen = { onNowPlayingChange(true) })
        TabBar(onSelectTab, current)
    }
}

private val FadeHeight = 16.dp

/** Draws a short fade into [colour] over the page just above, so lists disappear softly under the bottom bar. */
private fun Modifier.fadeAbove(colour: Color) =
    drawBehind {
        val height = FadeHeight.toPx()
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, colour), startY = -height, endY = 0f),
            topLeft = Offset(0f, -height),
            size = Size(size.width, height),
        )
    }

/** The tabs on the page's own background: the selected one is told by its filled icon, orange and weight. */
@Composable
private fun TabBar(
    onSelectTab: (TopLevelDestination) -> Unit,
    current: TopLevelDestination?,
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = destination == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(destination) },
                icon = {
                    val icon = if (selected) destination.selectedIcon else destination.unselectedIcon
                    Icon(icon, contentDescription = null)
                },
                label = { Text(destination.label, fontWeight = if (selected) FontWeight.Bold else null) },
                colors =
                    NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = Color.Transparent,
                    ),
            )
        }
    }
}
