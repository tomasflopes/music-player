package dev.tomasflopes.musicplayer.tools.analyser

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.nio.file.Files
import java.nio.file.Path

/** `state/first-seen.json`: NFC path to the epoch ms a song first appeared in a publish (ADR 0118). Never pruned. */
object FirstSeenFile {
    /** The map, or null when [path] does not exist. Throws [IllegalStateException] naming the file when it cannot be read. */
    fun read(path: Path): Map<String, Long>? {
        if (!Files.exists(path)) return null
        return try {
            Json
                .parseToJsonElement(Files.readString(path))
                .jsonObject
                .mapValues { it.value.jsonPrimitive.long }
        } catch (e: SerializationException) {
            throw IllegalStateException("$path cannot be read: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw IllegalStateException("$path cannot be read: ${e.message}", e)
        } catch (e: java.io.IOException) {
            throw IllegalStateException("$path cannot be read: ${e.message}", e)
        }
    }

    /** Sorted by path, so an unchanged map is an unchanged file. */
    fun write(seen: Map<String, Long>): String =
        buildJsonObject { seen.toSortedMap().forEach { (path, ms) -> put(path, JsonPrimitive(ms)) } }.toString()
}
