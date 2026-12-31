package dev.tomasflopes.musicplayer.core.model.sound

import java.text.Normalizer
import java.util.Locale

object SoundNeighbours {
    fun fileKey(pathOrName: String): String =
        Normalizer
            .normalize(pathOrName, Normalizer.Form.NFC)
            .substringAfterLast('/')
            .lowercase(Locale.ROOT)
            .removeSuffix(".mp3")

    fun nearest(
        space: SoundSpace,
        row: Int,
        k: Int,
        artistsOfSong: (Long) -> SongArtistKeys? = { null },
        guard: IsolationGuard = IsolationGuard(),
        fileKeyOfSong: (Long) -> String?,
    ): List<Neighbour> {
        val seedKey = fileKeyOfSong(space.songIds[row])
        val accept = { other: Int -> seedKey == null || fileKeyOfSong(space.songIds[other]) != seedKey }
        return guard.blend(space, row, k, accept, artistsOfSong)
    }
}
