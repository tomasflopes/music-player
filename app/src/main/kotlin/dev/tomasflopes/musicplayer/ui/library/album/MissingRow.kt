package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack

private const val ALL_UP_TO = 8
private const val FIRST_SHOWN = 5

sealed interface MissingRow {
    val key: String

    data class Title(
        val count: Int,
    ) : MissingRow {
        override val key: String get() = "missing-title"
    }

    data class Song(
        val track: MissingTrack,
    ) : MissingRow {
        override val key: String get() = "missing-${track.trackId}"
    }

    data class ShowAll(
        val count: Int,
    ) : MissingRow {
        override val key: String get() = "missing-all"
    }

    data class ShowHidden(
        val count: Int,
    ) : MissingRow {
        override val key: String get() = "missing-hidden"
    }
}

internal fun missingRows(
    missing: List<MissingTrack>,
    showAll: Boolean,
    showHidden: Boolean,
): List<MissingRow> {
    val (hidden, shown) = missing.partition { it.hidden }
    val cut = !showAll && shown.size > ALL_UP_TO
    return buildList {
        if (shown.isNotEmpty()) add(MissingRow.Title(shown.size))
        addAll((if (cut) shown.take(FIRST_SHOWN) else shown).map(MissingRow::Song))
        if (cut) add(MissingRow.ShowAll(shown.size))
        if (showHidden) {
            addAll(hidden.map(MissingRow::Song))
        } else if (hidden.isNotEmpty()) {
            add(MissingRow.ShowHidden(hidden.size))
        }
    }
}
