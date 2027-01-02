package dev.tomasflopes.musicplayer.ui.home.sections

import dev.tomasflopes.musicplayer.ui.mixes.MixItem
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistItem

internal sealed interface YoursRow {
    data class OfList(
        val card: DynamicListCard,
        val look: SmallTileLook,
    ) : YoursRow

    data class OfMix(
        val item: MixItem,
    ) : YoursRow

    data class OfPlaylist(
        val item: PlaylistItem,
    ) : YoursRow
}

internal const val YOURS_SHOWN = 6

internal fun yoursRows(
    lists: List<YoursRow.OfList>,
    mixes: List<MixItem>,
    playlists: List<PlaylistItem>,
): List<YoursRow> = lists + mixes.map { YoursRow.OfMix(it) } + playlists.map { YoursRow.OfPlaylist(it) }

internal fun List<YoursRow>.shown(expanded: Boolean): List<YoursRow> = if (expanded) this else take(YOURS_SHOWN)
