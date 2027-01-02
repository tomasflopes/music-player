package dev.tomasflopes.musicplayer.data.styles

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.styles.SongStyle
import dev.tomasflopes.musicplayer.core.model.styles.Style
import dev.tomasflopes.musicplayer.core.model.styles.StyleSource
import dev.tomasflopes.musicplayer.core.model.styles.Styles
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomStyleSource(
    private val db: MusicDatabase,
) : StyleSource {
    override fun observe(): Flow<Styles> =
        combine(observeStyles(), db.styleDao().observeSongStyles()) { styles, songs ->
            Styles(
                styles,
                songs.map { SongStyle(SongId(it.songId), it.styleId, it.margin) },
            )
        }.distinctUntilChanged()

    override fun observeStyles(): Flow<List<Style>> =
        db
            .styleDao()
            .observeStyles()
            .map { rows -> rows.map { Style(it.id, it.name) } }
            .distinctUntilChanged()
}
