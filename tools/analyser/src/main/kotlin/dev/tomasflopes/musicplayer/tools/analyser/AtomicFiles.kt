package dev.tomasflopes.musicplayer.tools.analyser

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Writes whole files so a reader sees the old one or the new one, never half (ADR 0120). */
internal object AtomicFiles {
    /**
     * Writes [content] to [target] through `<name>.tmp` and an atomic move, unless [same] says the file already holds
     * it. Returns true when it wrote. An untouched file keeps its modified time, so devices do not fetch it again.
     */
    fun writeIfChanged(
        target: Path,
        content: String,
        same: (existing: String) -> Boolean = { it == content },
    ): Boolean {
        if (Files.exists(target) && same(Files.readString(target))) return false
        val temp = target.resolveSibling("${target.fileName}.tmp")
        Files.writeString(temp, content)
        Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        return true
    }
}
