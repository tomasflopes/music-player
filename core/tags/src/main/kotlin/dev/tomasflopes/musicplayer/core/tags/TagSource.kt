package dev.tomasflopes.musicplayer.core.tags

import java.io.InputStream

interface TagSource {
    val fileName: String

    fun openStream(): InputStream

    fun readTail(byteCount: Int): ByteArray?
}
