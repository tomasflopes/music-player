package dev.tomasflopes.musicplayer.ui.story

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.stats.periodLabel
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

private val HeaderHeight = 72.dp
private const val AHEAD = 0.28f

/** The full-screen story (ADR 0168): turned by a swipe or a tap, never by a timer, and silent. */
@Composable
fun StoryScreen(
    onClose: () -> Unit,
    viewModel: StoryViewModel = hiltViewModel(),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val loaded = data
    if (loaded == null) {
        Box(Modifier.fillMaxSize().background(Palette.bone))
        return
    }
    val pages = remember(loaded) { viewModel.pages.filter { it.hasContent(loaded.wrapped) } }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val onLight = pages[pager.currentPage].onLight(loaded.wrapped)
    LightSystemBars(onLight)

    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val safe =
        PaddingValues(top = bars.calculateTopPadding() + HeaderHeight, bottom = bars.calculateBottomPadding())

    fun turn(to: Int) {
        if (to in pages.indices) scope.launch { pager.animateScrollToPage(to) }
    }
    val turns =
        listOf(
            CustomAccessibilityAction("Next page") {
                turn(pager.currentPage + 1)
                true
            },
            CustomAccessibilityAction("Previous page") {
                turn(pager.currentPage - 1)
                true
            },
        )
    Box(
        Modifier.fillMaxSize().pointerInput(pages.size) {
            detectTapGestures { turn(pageAfterTap(it.x, size.width.toFloat(), pager.currentPage, pages.size)) }
        },
    ) {
        HorizontalPager(pager, key = { pages[it].id }) { index ->
            pages[index].Content(loaded, StoryActions(close = onClose, playTop = { viewModel.playTop(onClose) }), safe)
        }
        Header(
            label = periodLabel(viewModel.period),
            page = pager.currentPage,
            count = pages.size,
            color = if (onLight) Palette.onBone else Palette.onSurface,
            turns = turns,
            onClose = onClose,
            modifier = Modifier.padding(top = bars.calculateTopPadding()),
        )
    }
}

@Composable
private fun Header(
    label: String,
    page: Int,
    count: Int,
    color: Color,
    turns: List<CustomAccessibilityAction>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.s)) {
        Row(
            Modifier.fillMaxWidth().padding(top = Spacing.xxs).clearAndSetSemantics {
                contentDescription = "Page ${page + 1} of $count"
                customActions = turns
            },
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxxs),
        ) {
            repeat(count) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(if (it <= page) color else color.copy(alpha = AHEAD), CircleShape),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = color,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = Spacing.xxs).semantics { customActions = turns },
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close story", tint = color)
            }
        }
    }
}

/** Dark status and navigation icons while a light page shows; light again when the story closes. */
@Composable
private fun LightSystemBars(light: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(light) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
        onDispose {
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
}
