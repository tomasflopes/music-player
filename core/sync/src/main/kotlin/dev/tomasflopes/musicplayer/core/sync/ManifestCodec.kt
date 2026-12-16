package dev.tomasflopes.musicplayer.core.sync

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/** `manifest.json`: one JSON object, written and read with the JSON element API like `ProfileExportCodec` (ADR 0118) */
object ManifestCodec {
    const val VERSION = 1

    /** Files are written sorted by path; the counts are computed. */
    fun write(manifest: Manifest): String {
        val files = manifest.files.sortedBy { it.path }
        return buildJsonObject {
            put("manifest_version", VERSION)
            put("generated_at", manifest.generatedAt)
            put("profiler_version", manifest.profilerVersion)
            put("music_root", manifest.musicRoot)
            put("file_count", files.size)
            put("total_bytes", files.sumOf { it.size })
            put("files", JsonArray(files.map { fileJson(it) }))
        }.toString()
    }

    /** Throws [ManifestFormatException] when the text is malformed or fails any check in [checkPaths] or the counts. */
    fun read(text: String): Manifest =
        try {
            val json = Json.parseToJsonElement(text).jsonObject
            val version = json.getValue("manifest_version").jsonPrimitive.int
            if (version != VERSION) throw ManifestFormatException("manifest_version is $version, expected $VERSION")
            val files = json.getValue("files").jsonArray.map { fileOf(it.jsonObject) }
            checkPaths(files.map { it.path })
            check(json, "file_count", files.size.toLong())
            check(json, "total_bytes", files.sumOf { it.size })
            Manifest(
                generatedAt = json.getValue("generated_at").jsonPrimitive.long,
                profilerVersion = json.getValue("profiler_version").jsonPrimitive.int,
                musicRoot = json.getValue("music_root").jsonPrimitive.content,
                files = files,
            )
        } catch (e: SerializationException) {
            throw ManifestFormatException("The manifest is not valid JSON: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw ManifestFormatException("The manifest is not shaped like a manifest: ${e.message}", e)
        } catch (e: NoSuchElementException) {
            throw ManifestFormatException("The manifest lacks a field: ${e.message}", e)
        }

    private fun fileJson(file: ManifestFile): JsonObject =
        buildJsonObject {
            put("path", file.path)
            put("size", file.size)
            put("modified_ms", file.modifiedMs)
            put("first_seen_ms", file.firstSeenMs)
        }

    private fun fileOf(json: JsonObject) =
        ManifestFile(
            path = json.getValue("path").jsonPrimitive.content,
            size = json.getValue("size").jsonPrimitive.long,
            modifiedMs = json.getValue("modified_ms").jsonPrimitive.long,
            firstSeenMs = json.getValue("first_seen_ms").jsonPrimitive.long,
        )

    private fun check(
        json: JsonObject,
        field: String,
        actual: Long,
    ) {
        val stated = json.getValue(field).jsonPrimitive.long
        if (stated != actual) throw ManifestFormatException("$field is $stated but the list gives $actual")
    }

    /** No path may be empty, absolute, repeated, or have an empty, `.` or `..` segment (it would escape the folder). */
    private fun checkPaths(paths: List<String>) {
        val seen = HashSet<String>()
        for (path in paths) {
            val problem =
                when {
                    path.isEmpty() -> "A path is empty"
                    path.startsWith("/") -> "Path is absolute: $path"
                    path.split('/').any { it.isEmpty() || it == "." || it == ".." } ->
                        "Path has an empty, '.' or '..' segment: $path"
                    !seen.add(path) -> "Path appears twice: $path"
                    else -> null
                }
            if (problem != null) throw ManifestFormatException(problem)
        }
    }
}
