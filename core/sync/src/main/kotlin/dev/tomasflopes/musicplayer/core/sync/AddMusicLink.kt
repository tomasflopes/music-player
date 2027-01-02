package dev.tomasflopes.musicplayer.core.sync

import java.net.URLEncoder

data class WantedSong(
    val artist: String,
    val title: String,
    val album: String,
    val seconds: Int,
)

object AddMusicLink {
    const val MAX_TEXT = 500

    fun of(
        page: String?,
        text: String,
    ): String? {
        if (page.isNullOrBlank()) return null
        val cut = text.take(MAX_TEXT).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
        return "$page/?add=" + encoded(cut)
    }

    fun of(
        page: String?,
        song: WantedSong,
    ): String? {
        val link = of(page, "${song.artist} - ${song.title}") ?: return null
        return link + "&artist=${encoded(song.artist)}&title=${encoded(song.title)}" +
            "&album=${encoded(song.album)}&seconds=${song.seconds}"
    }

    private fun encoded(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
