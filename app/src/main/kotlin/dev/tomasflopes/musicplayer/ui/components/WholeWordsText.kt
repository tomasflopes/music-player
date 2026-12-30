package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

private const val MIN_SP = 13f

/** Whether a layout whose lines end at [lineEnds] cuts a word of [text] in two. */
internal fun breaksAWord(
    text: String,
    lineEnds: List<Int>,
): Boolean =
    lineEnds.any { end ->
        end in 1 until text.length && !text[end - 1].isWhitespace() && !text[end].isWhitespace() && text[end - 1] != '-'
    }

/**
 * [text] in [style], made smaller a step at a time, down to 13 sp, until no line ends inside a word. It shrinks by
 * its own layout, so it also works where the parent asks for intrinsic sizes.
 */
@Composable
fun WholeWordsText(
    text: String,
    style: TextStyle,
    maxLines: Int,
) {
    var size by remember(text, style) { mutableStateOf(style.fontSize) }
    Text(
        text = text,
        style = style.copy(fontSize = size, lineHeight = style.lineHeight * (size.value / style.fontSize.value)),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout ->
            val lineEnds = List(layout.lineCount) { layout.getLineEnd(it) }
            if (size.value > MIN_SP && breaksAWord(text, lineEnds)) size = maxOf(MIN_SP, size.value - 1).sp
        },
    )
}
