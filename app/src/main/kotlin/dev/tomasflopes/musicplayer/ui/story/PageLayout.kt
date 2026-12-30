package dev.tomasflopes.musicplayer.ui.story

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/**
 * A page's [words] over its [picture]. The picture takes what height is left, but never less than [minPicture]:
 * on a small screen or with large text the picture shrinks first and then the page scrolls, so nothing overlaps.
 */
@Composable
internal fun PageLayout(
    safe: PaddingValues,
    minPicture: Dp,
    words: @Composable ColumnScope.() -> Unit,
    picture: @Composable () -> Unit,
) {
    // Below the header, so scrolled words never run under it.
    BoxWithConstraints(Modifier.fillMaxSize().padding(top = safe.calculateTopPadding())) {
        val viewport = constraints.maxHeight
        Layout(
            contents =
                listOf<@Composable () -> Unit>(
                    {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.l, vertical = Spacing.s),
                            content = words,
                        )
                    },
                    picture,
                ),
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) { (wordsIn, pictureIn), constraints ->
            val text = wordsIn.first().measure(constraints.copy(minHeight = 0))
            val height = maxOf(minPicture.roundToPx(), viewport - text.height)
            val art = pictureIn.first().measure(Constraints.fixed(constraints.maxWidth, height))
            layout(constraints.maxWidth, text.height + height) {
                text.place(0, 0)
                art.place(0, text.height)
            }
        }
    }
}
