package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.art.quietOnTint
import dev.tomasflopes.musicplayer.ui.nowplaying.deepened
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val HeaderHeight = 240.dp
private val BarHeight = 56.dp
private val RoundSize = 48.dp
private const val SCRIM_ALPHA = 0.6f
private const val QUIET_ALPHA = 0.14f
private const val NAME_ALPHA = 0.15f
private const val FADE_FROM = 0.4f
private const val NAME_AT = 0.7f

/** A round 48 dp button: orange when [primary], else translucent. */
@Composable
fun RoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_ALPHA),
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(RoundSize),
        colors =
            if (primary) {
                IconButtonDefaults.filledIconButtonColors()
            } else {
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = container,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            },
    ) {
        Icon(icon, contentDescription = label)
    }
}

/**
 * The page of an artist or an album (ADR 0171): [picture] fading into [tint], Back and "More options" over it, the
 * name with the round [buttons] at its lower edge, then [content]. Once the name has scrolled away a bar in the tint
 * stays at the top with the name and the [mainButton]. [selectionBar] sits above everything while songs are ticked.
 */
@Composable
fun DetailPage(
    name: String,
    nameMax: Dp,
    nameMin: Dp,
    tint: Color,
    picture: @Composable (Modifier) -> Unit,
    onBack: () -> Unit,
    onMore: () -> Unit,
    mainButton: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    selecting: Boolean,
    selectionBar: @Composable () -> Unit,
    subtitle: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    var headerHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barPx = with(density) { (BarHeight + if (selecting) 0.dp else statusTop).roundToPx() }
    // The name sits at the header's lower edge, so it has left once only the bar's height of header remains.
    val collapsed by remember(barPx) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > headerHeight - barPx }
    }
    // Quiet text on a tint must stay readable for rows and their menus alike.
    val colours = MaterialTheme.colorScheme.copy(onSurfaceVariant = quietOnTint())
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tint, tint.deepened())))) {
        if (selecting) {
            Box(Modifier.background(MaterialTheme.colorScheme.surfaceVariant).statusBarsPadding()) { selectionBar() }
        }
        val below = if (selecting) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier
        Box(below.weight(1f)) {
            MaterialTheme(colorScheme = colours) {
                LazyColumn(Modifier.fillMaxSize(), state = state) {
                    item(key = "header") {
                        Header(
                            name,
                            nameMax,
                            nameMin,
                            picture,
                            buttons,
                            subtitle,
                            Modifier.onSizeChanged { headerHeight = it.height },
                        )
                    }
                    content()
                }
            }
            TopBar(name, tint, collapsed, onBack, onMore, mainButton)
        }
    }
}

@Composable
private fun Header(
    name: String,
    nameMax: Dp,
    nameMin: Dp,
    picture: @Composable (Modifier) -> Unit,
    buttons: @Composable () -> Unit,
    subtitle: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrim = MaterialTheme.colorScheme.scrim
    Box(modifier.fillMaxWidth()) {
        // The picture fades itself out, so the page's own gradient shows through and no edge can appear.
        picture(Modifier.matchParentSize().fadingOut())
        // Keeps the status bar readable on a white picture.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to scrim.copy(alpha = SCRIM_ALPHA), 0.25f to Color.Transparent),
            ),
        )
        // A second line of the name makes the header taller rather than cover the buttons above.
        Column(Modifier.fillMaxWidth().heightIn(min = HeaderHeight), verticalArrangement = Arrangement.Bottom) {
            Spacer(Modifier.statusBarsPadding().height(BarHeight + Spacing.xxs))
            Row(
                Modifier.fillMaxWidth().padding(start = Spacing.m, end = Spacing.m, bottom = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Column(Modifier.weight(1f)) {
                    FitText(name, nameMax, nameMin, Modifier.semantics { heading() }, wrapAtMin = true)
                    subtitle()
                }
                buttons()
            }
        }
    }
}

/** Opaque at the top, gone at the bottom, and faint where the name stands. */
private fun Modifier.fadingOut(): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(
                FADE_FROM to Color.Black,
                NAME_AT to Color.Black.copy(alpha = NAME_ALPHA),
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** Back and "More options" are always here; the rest fades in once the header's name has left. */
@Composable
private fun TopBar(
    name: String,
    tint: Color,
    collapsed: Boolean,
    onBack: () -> Unit,
    onMore: () -> Unit,
    mainButton: @Composable () -> Unit,
) {
    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA)
    Box(Modifier.fillMaxWidth()) {
        AnimatedVisibility(collapsed, Modifier.matchParentSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.background(tint))
        }
        Row(
            Modifier.statusBarsPadding().height(BarHeight).padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, container = scrim)
            Box(Modifier.weight(1f)) {
                androidx.compose.animation.AnimatedVisibility(collapsed, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (collapsed) mainButton()
            RoundButton(Icons.Default.MoreVert, "More options", onMore, container = scrim)
        }
    }
}
