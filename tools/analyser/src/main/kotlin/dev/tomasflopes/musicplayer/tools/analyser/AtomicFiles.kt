package dev.tomasflopes.musicplayer.tools.analyser

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal object AtomicFiles {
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
