package dev.tomasflopes.musicplayer.ui.home.sections

import dev.tomasflopes.musicplayer.ui.mixes.MixItem

/** One tile of "Your mixes". */
internal sealed interface QuickTile {
    data class Rewind(
        val card: DynamicListCard,
    ) : QuickTile

    data class OfMix(
        val item: MixItem,
    ) : QuickTile
}

internal const val QUICK_TILES_SHOWN = 6

/** Rewind first when there is one, then the mixes as given. */
internal fun quickTiles(
    rewind: DynamicListCard?,
    mixes: List<MixItem>,
): List<QuickTile> = listOfNotNull(rewind?.let { QuickTile.Rewind(it) }) + mixes.map { QuickTile.OfMix(it) }

/** The first six until the owner asks for all. */
internal fun List<QuickTile>.shown(expanded: Boolean): List<QuickTile> = if (expanded) this else take(QUICK_TILES_SHOWN)
