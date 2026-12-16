package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ManifestCodecTest {
    private val sample =
        Manifest(
            generatedAt = 5L,
            profilerVersion = 1,
            musicRoot = "Music",
            files = listOf(ManifestFile("b/Nós.mp3", 20L, 2L, 3L), ManifestFile("a.mp3", 10L, 0L, 0L)),
        )

    private fun reject(
        text: String,
        part: String,
    ) {
        val error = assertThrows(ManifestFormatException::class.java) { ManifestCodec.read(text) }
        assertTrue(error.message!!.contains(part), error.message)
    }

    private fun withPaths(vararg paths: String): String {
        val files = paths.joinToString(",") { """{"path":"$it","size":1,"modified_ms":0,"first_seen_ms":0}""" }
        return """{"manifest_version":1,"generated_at":0,"profiler_version":1,"music_root":"M",""" +
            """"file_count":${paths.size},"total_bytes":${paths.size},"files":[$files]}"""
    }

    @Test
    fun `a manifest survives a round trip with its files sorted`() {
        val text = ManifestCodec.write(sample)

        assertEquals(sample.copy(files = sample.files.sortedBy { it.path }), ManifestCodec.read(text))
        assertTrue(text.contains(""""file_count":2,"total_bytes":30"""), text)
    }

    @Test
    fun `the written shape is the documented one`() {
        val one = Manifest(0L, 1, "Music", listOf(ManifestFile("HH/Nós.mp3", 10L, 0L, 0L)))

        assertEquals(
            """{"manifest_version":1,"generated_at":0,"profiler_version":1,"music_root":"Music","file_count":1,""" +
                """"total_bytes":10,"files":[{"path":"HH/Nós.mp3","size":10,"modified_ms":0,"first_seen_ms":0}]}""",
            ManifestCodec.write(one),
        )
    }

    @Test
    fun `malformed json is rejected`() {
        reject("{not json", "not valid JSON")
        reject("[]", "not shaped")
    }

    @Test
    fun `another manifest version is rejected`() {
        val text = ManifestCodec.write(sample)

        reject(text.replace(""""manifest_version":1""", """"manifest_version":2"""), "manifest_version")
    }

    @Test
    fun `counts that do not match the list are rejected`() {
        val text = ManifestCodec.write(sample)

        reject(text.replace(""""file_count":2""", """"file_count":3"""), "file_count")
        reject(text.replace(""""total_bytes":30""", """"total_bytes":31"""), "total_bytes")
    }

    @Test
    fun `a repeated path is rejected`() = reject(withPaths("a.mp3", "a.mp3"), "twice")

    @Test
    fun `paths that could leave the folder are rejected`() {
        reject(withPaths(""), "empty")
        reject(withPaths("/etc/a.mp3"), "absolute")
        reject(withPaths("a//b.mp3"), "segment")
        reject(withPaths("a/"), "segment")
        reject(withPaths("./a.mp3"), "segment")
        reject(withPaths("a/../b.mp3"), "segment")
        reject(withPaths(".."), "segment")
    }

    @Test
    fun `a missing field is rejected`() = reject("""{"manifest_version":1}""", "lacks")
}
