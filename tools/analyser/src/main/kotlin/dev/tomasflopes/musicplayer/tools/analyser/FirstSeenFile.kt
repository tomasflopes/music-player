package dev.tomasflopes.musicplayer.tools.analyser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.nio.file.Files
import java.nio.file.Path

object FirstSeenFile {
    fun read(path: Path): Map<String, Long>? {
        if (!Files.exists(path)) return null
        return try {
            Json
                .parseToJsonElement(Files.readString(path))
                .jsonObject
                .mapValues { it.value.jsonPrimitive.long }
        } catch (e: IllegalArgumentException) {
            throw IllegalStateException("$path cannot be read: ${e.message}", e)
        } catch (e: java.io.IOException) {
            throw IllegalStateException("$path cannot be read: ${e.message}", e)
        }
    }

    fun write(seen: Map<String, Long>): String =
        buildJsonObject { seen.toSortedMap().forEach { (path, ms) -> put(path, JsonPrimitive(ms)) } }.toString()
}
