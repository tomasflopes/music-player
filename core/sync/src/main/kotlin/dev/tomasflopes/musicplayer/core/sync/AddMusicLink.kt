package dev.tomasflopes.musicplayer.core.sync

import java.net.URLEncoder

object AddMusicLink {
    const val MAX_TEXT = 500

    fun of(
        page: String?,
        text: String,
    ): String? {
        if (page.isNullOrBlank()) return null
        val cut = text.take(MAX_TEXT).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
        return "$page/?add=" + URLEncoder.encode(cut, "UTF-8").replace("+", "%20")
    }
}
