package dev.tomasflopes.musicplayer.ui.search

import dev.tomasflopes.musicplayer.ui.components.TopButton

/** The round buttons of a top result, the orange one first. A song's second control is its menu, not a button. */
internal fun topButtons(item: SearchItem): List<TopButton> =
    when (item) {
        is ArtistItem -> listOf(TopButton.SHUFFLE, TopButton.PLAY_IN_ORDER)
        is AlbumItem -> listOf(TopButton.PLAY_IN_ORDER, TopButton.SHUFFLE)
        is SongItem -> listOf(TopButton.PLAY)
    }

internal fun TopButton.press(
    item: SearchItem,
    play: (SearchItem) -> Unit,
    shuffle: (SearchItem) -> Unit,
) = if (this == TopButton.SHUFFLE) shuffle(item) else play(item)
