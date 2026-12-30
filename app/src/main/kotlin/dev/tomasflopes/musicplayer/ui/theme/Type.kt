package dev.tomasflopes.musicplayer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.tomasflopes.musicplayer.R

/** The one typeface (ADR 0159): a variable file, one entry per weight the app uses. */
@OptIn(ExperimentalTextApi::class)
private val Figtree =
    FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)
            .map { weight ->
                val settings = FontVariation.Settings(FontVariation.weight(weight.weight))
                Font(R.font.figtree, weight, variationSettings = settings)
            },
    )

private fun style(
    size: Int,
    line: Int,
    weight: FontWeight,
    spacing: Double = 0.0,
) = TextStyle(
    fontFamily = Figtree,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.sp,
)

/** Digits of one width, for times, durations and counts that stand in a column. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val MusicPlayerTypography =
    Typography(
        displayLarge = style(84, 88, FontWeight.ExtraBold, -3.0),
        displayMedium = style(34, 40, FontWeight.ExtraBold, -0.8),
        displaySmall = style(28, 33, FontWeight.ExtraBold, -0.6),
        headlineLarge = style(34, 36, FontWeight.ExtraBold, -1.0),
        headlineMedium = style(28, 33, FontWeight.ExtraBold, -0.6),
        headlineSmall = style(22, 28, FontWeight.Bold, -0.3),
        titleLarge = style(18, 23, FontWeight.Bold),
        titleMedium = style(15, 20, FontWeight.SemiBold),
        titleSmall = style(14, 19, FontWeight.SemiBold),
        bodyLarge = style(16, 22, FontWeight.Normal),
        bodyMedium = style(14, 19, FontWeight.Normal),
        bodySmall = style(13, 18, FontWeight.Normal),
        labelLarge = style(15, 20, FontWeight.Bold),
        labelMedium = style(13, 18, FontWeight.SemiBold),
        labelSmall = style(12, 16, FontWeight.SemiBold),
    )
