package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.core.analysis.HandBuiltProfilerV1
import dev.tomasflopes.musicplayer.core.analysis.PcmBuffer
import dev.tomasflopes.musicplayer.core.analysis.PcmChunkSink
import dev.tomasflopes.musicplayer.core.analysis.PcmDecodeException
import dev.tomasflopes.musicplayer.core.analysis.PcmInfo
import dev.tomasflopes.musicplayer.core.analysis.PcmSource
import dev.tomasflopes.musicplayer.core.analysis.ProfileExportCodec
import dev.tomasflopes.musicplayer.core.sync.Manifest
import dev.tomasflopes.musicplayer.core.sync.ManifestCodec
import dev.tomasflopes.musicplayer.core.sync.ManifestFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import java.text.Normalizer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.sin

class PublishCommandTest {
    @TempDir
    lateinit var dir: Path

    private class FakeSource(
        private val onDecode: (String) -> Unit = {},
    ) : PcmSource {
        val decoded = AtomicInteger()

        override fun info(location: String) = PcmInfo(RATE, 1, SECONDS * 1_000L)

        override fun decodeAll(location: String): PcmBuffer {
            if ("bad" in location) throw PcmDecodeException("cannot decode")
            onDecode(location)
            decoded.incrementAndGet()
            val hz = 200.0 + location.length
            val samples = FloatArray(RATE * SECONDS) { (0.4 * sin(2.0 * PI * hz * it / RATE)).toFloat() }
            return PcmBuffer(RATE, 1, 0L, samples)
        }

        override fun decodeWindow(
            location: String,
            startMs: Long,
            lengthMs: Long,
        ): PcmBuffer = decodeAll(location)

        override fun decodeStream(
            location: String,
            sink: PcmChunkSink,
        ) {
            val pcm = decodeAll(location)
            sink.begin(pcm.sampleRate, pcm.channels)
            sink.accept(pcm.samples, pcm.samples.size)
        }
    }

    private class Result(
        val code: Int,
        val text: String,
        val err: String,
    )

    private var now = 5_000_000L
    private val root: Path get() = dir.resolve("music")
    private val pub: Path get() = dir.resolve("pub")

    private fun song(
        name: String,
        bytes: Int = 10,
        modified: Long = 1_000_000L,
    ) {
        val file = root.resolve(name)
        Files.createDirectories(file.parent)
        Files.write(file, ByteArray(bytes))
        Files.setLastModifiedTime(file, FileTime.fromMillis(modified))
    }

    private fun publish(
        source: PcmSource = FakeSource(),
        tools: ToolsCheck = ToolsCheck { null },
        allowShrink: Boolean = false,
    ): Result {
        val text = ByteArrayOutputStream()
        val errors = ByteArrayOutputStream()
        val before = System.err
        System.setErr(PrintStream(errors))
        try {
            val command = PublishCommand(source, HandBuiltProfilerV1(), tools, { now }, PrintStream(text))
            val code = command.run(PublishOptions(root, pub, threads = 2, allowShrink = allowShrink))
            return Result(code, text.toString(), errors.toString())
        } finally {
            System.setErr(before)
        }
    }

    private fun manifest(): Manifest = ManifestCodec.read(Files.readString(pub.resolve("manifest.json")))

    private fun profilePaths(): List<String> =
        ProfileExportCodec.read(Files.readAllLines(pub.resolve("profiles.jsonl"))).records.map { it.path }

    private fun firstSeen() = FirstSeenFile.read(pub.resolve("state/first-seen.json"))!!

    private fun published() = listOf("manifest.json", "profiles.jsonl", "state/first-seen.json").map { pub.resolve(it) }

    private fun bytes(paths: List<Path>) = paths.map { if (Files.exists(it)) Files.readAllBytes(it).toList() else null }

    private fun writeManifest(
        count: Int,
        present: Int = 0,
    ) {
        Files.createDirectories(pub)
        val files = (0 until count).map { ManifestFile("old$it.mp3", 1L, 0L, 0L) }
        Files.writeString(pub.resolve("manifest.json"), ManifestCodec.write(Manifest(0L, 1, "music", files)))
        repeat(present) { song("old$it.mp3") }
    }

    @Test
    fun `a first publish writes the manifest and the profiles and uses modified times as first seen`() {
        song("a.mp3", modified = 1_000L)
        song("Sub/b.mp3", bytes = 20, modified = 2_000L)
        song("future.mp3", modified = now + 99_999L)

        val result = publish()

        assertEquals(0, result.code)
        val manifest = manifest()
        assertEquals(listOf("Sub/b.mp3", "a.mp3", "future.mp3"), manifest.files.map { it.path })
        assertEquals(listOf(2_000L, 1_000L, now), manifest.files.map { it.firstSeenMs })
        assertEquals(listOf(2_000L, 1_000L, now + 99_999L), manifest.files.map { it.modifiedMs })
        assertEquals("music", manifest.musicRoot)
        assertEquals(now, manifest.generatedAt)
        assertEquals(listOf("Sub/b.mp3", "a.mp3", "future.mp3"), profilePaths())
        assertTrue(Files.exists(pub.resolve("state/profiles-v1.jsonl")))
        assertTrue(result.text.contains("Songs 3, newly analysed 3, failed 0, left out 0"), result.text)
    }

    @Test
    fun `names stored decomposed on disk are published composed`() {
        song(Normalizer.normalize("Nós.mp3", Normalizer.Form.NFD))

        publish()

        assertEquals(listOf(Normalizer.normalize("Nós.mp3", Normalizer.Form.NFC)), manifest().files.map { it.path })
    }

    @Test
    fun `a song added later gets the clock and the others keep their first seen`() {
        song("a.mp3", modified = 1_000L)
        publish()
        now = 9_000_000L
        song("b.mp3", modified = 2_000L)

        publish()

        assertEquals(mapOf("a.mp3" to 1_000L, "b.mp3" to now), manifest().files.associate { it.path to it.firstSeenMs })
    }

    @Test
    fun `a retagged song keeps its first seen and is analysed again`() {
        song("a.mp3", modified = 1_000L)
        publish()
        now = 9_000_000L
        song("a.mp3", bytes = 30, modified = 8_000L)
        val source = FakeSource()

        publish(source)

        assertEquals(1, source.decoded.get())
        val file = manifest().files.single()
        assertEquals(30L, file.size)
        assertEquals(1_000L, file.firstSeenMs)
        val records = ProfileExportCodec.read(Files.readAllLines(pub.resolve("profiles.jsonl"))).records
        assertEquals(30L, records.single().size)
    }

    @Test
    fun `a renamed song is new and the old path leaves both published files`() {
        song("a.mp3", modified = 1_000L)
        song("keep.mp3", modified = 1_000L)
        publish()
        now = 9_000_000L
        Files.move(root.resolve("a.mp3"), root.resolve("z.mp3"))

        publish()

        assertEquals(listOf("keep.mp3", "z.mp3"), manifest().files.map { it.path })
        assertEquals(listOf("keep.mp3", "z.mp3"), profilePaths())
        assertEquals(now, manifest().files.last().firstSeenMs)
        assertEquals(1_000L, firstSeen()["a.mp3"])
    }

    @Test
    fun `an empty folder is refused and nothing changes`() {
        Files.createDirectories(root)
        writeManifest(3)
        val before = bytes(published())

        val result = publish(allowShrink = true)

        assertEquals(1, result.code)
        assertTrue(result.err.contains("No .mp3 files"), result.err)
        assertEquals(before, bytes(published()))
    }

    @Test
    fun `a library below ninety percent is refused and the published files stay byte identical`() {
        writeManifest(count = 100, present = 89)
        val before = bytes(published())
        val source = FakeSource()

        val result = publish(source)

        assertEquals(1, result.code)
        assertEquals(0, source.decoded.get())
        assertEquals(before, bytes(published()))
        assertFalse(Files.exists(pub.resolve("state/profiles-v1.jsonl")))
    }

    @Test
    fun `exactly ninety percent passes`() {
        writeManifest(count = 10, present = 9)

        assertEquals(0, publish().code)
        assertEquals(9, manifest().files.size)
    }

    @Test
    fun `allow shrink skips the shrink check`() {
        writeManifest(count = 10, present = 2)

        assertEquals(0, publish(allowShrink = true).code)
        assertEquals(2, manifest().files.size)
    }

    @Test
    fun `an unreadable manifest is never replaced`() {
        song("a.mp3")
        Files.createDirectories(pub)
        Files.writeString(pub.resolve("manifest.json"), "{broken")
        val before = bytes(published())

        val result = publish(allowShrink = true)

        assertEquals(1, result.code)
        assertTrue(result.err.contains("manifest.json"), result.err)
        assertEquals(before, bytes(published()))
    }

    @Test
    fun `an unreadable first seen file is never reset`() {
        song("a.mp3")
        publish()
        Files.writeString(pub.resolve("state/first-seen.json"), "nonsense")
        val before = bytes(published())

        val result = publish()

        assertEquals(1, result.code)
        assertTrue(result.err.contains("first-seen.json"), result.err)
        assertEquals(before, bytes(published()))
    }

    @Test
    fun `an interrupted run resumes without analysing finished songs again`() {
        song("a.mp3")
        song("b.mp3")
        publish()
        val working = pub.resolve("state/profiles-v1.jsonl")
        val lines = Files.readAllLines(working)
        Files.writeString(working, (lines.dropLast(1) + lines.last().dropLast(30)).joinToString("\n"))
        published().forEach { Files.delete(it) }
        val source = FakeSource()

        publish(source)

        assertEquals(1, source.decoded.get())
        assertEquals(listOf("a.mp3", "b.mp3"), profilePaths())
        assertEquals(2, manifest().files.size)
    }

    @Test
    fun `a song that cannot be decoded is listed and published without a profile`() {
        song("good.mp3")
        song("bad.mp3")

        val result = publish()

        assertEquals(0, result.code)
        assertTrue(result.text.contains("failed: bad.mp3: cannot decode"), result.text)
        assertEquals(listOf("bad.mp3", "good.mp3"), manifest().files.map { it.path })
        assertEquals(listOf("good.mp3"), profilePaths())
    }

    @Test
    fun `a library whose only song fails still publishes`() {
        song("bad.mp3")

        assertEquals(0, publish().code)
        assertEquals(listOf("bad.mp3"), manifest().files.map { it.path })
        assertEquals(emptyList<String>(), profilePaths())
    }

    @Test
    fun `missing ffmpeg publishes nothing`() {
        song("a.mp3")

        val result = publish(tools = ToolsCheck { "ffmpeg cannot be started" })

        assertEquals(1, result.code)
        assertTrue(result.err.contains("ffmpeg cannot be started"), result.err)
        assertEquals(listOf<Any?>(null, null, null), bytes(published()))
    }

    @Test
    fun `a file that changes during the run is left out until the next run`() {
        song("a.mp3")
        song("b.mp3")
        val touching = FakeSource { if (it.endsWith("b.mp3")) Files.write(Path.of(it), ByteArray(99)) }

        val result = publish(touching)

        assertEquals(listOf("a.mp3"), manifest().files.map { it.path })
        assertEquals(listOf("a.mp3"), profilePaths())
        assertTrue(result.text.contains("left out 1"), result.text)
        assertTrue(result.text.contains("b.mp3"), result.text)
        val next = FakeSource()
        publish(next)
        assertEquals(1, next.decoded.get())
        assertEquals(listOf("a.mp3", "b.mp3"), manifest().files.map { it.path })
        assertEquals(listOf("a.mp3", "b.mp3"), profilePaths())
    }

    @Test
    fun `a file completed while being decoded gets no profile and is analysed again`() {
        song("a.mp3")
        song("b.mp3")
        publish(FakeSource { if (it.endsWith("b.mp3")) Files.write(Path.of(it), ByteArray(99)) })

        val working = ProfileExportCodec.read(Files.readAllLines(pub.resolve("state/profiles-v1.jsonl"))).records
        assertEquals(listOf("a.mp3"), working.map { it.path })
        val next = FakeSource()
        publish(next)
        assertEquals(1, next.decoded.get())
        assertEquals(listOf("a.mp3", "b.mp3"), profilePaths())
    }

    @Test
    fun `a file deleted while being decoded is left out, not failed`() {
        song("a.mp3")
        song("b.mp3")
        song("c.mp3")
        val deleting =
            FakeSource {
                if (!it.endsWith("a.mp3")) Files.delete(Path.of(it))
                if (it.endsWith("c.mp3")) throw PcmDecodeException("no such file")
            }

        val result = publish(deleting, allowShrink = true)

        assertEquals(0, result.code)
        assertTrue(result.text.contains("newly analysed 1, failed 0, left out 2"), result.text)
        assertEquals(listOf("a.mp3"), profilePaths())
    }

    @Test
    fun `files all vanishing during a run are refused and the published files stay byte identical`() {
        song("a.mp3")
        publish()
        song("b.mp3")
        val before = bytes(published())
        val unmounting =
            FakeSource {
                root.toFile().listFiles()!!.forEach { file -> file.delete() }
                throw PcmDecodeException("no such file")
            }

        val result = publish(unmounting, allowShrink = true)

        assertEquals(1, result.code)
        assertTrue(result.err.contains("changed or vanished during the run"), result.err)
        assertEquals(before, bytes(published()))
    }

    @Test
    fun `too few files left after the run are refused unless shrinking is allowed`() {
        writeManifest(count = 10, present = 9)
        song("new.mp3")
        val before = bytes(published())
        val deleting =
            FakeSource {
                if (it.endsWith("new.mp3")) {
                    Files.deleteIfExists(root.resolve("old0.mp3"))
                    Files.deleteIfExists(root.resolve("old1.mp3"))
                }
            }

        val result = publish(deleting)

        assertEquals(1, result.code)
        assertTrue(result.err.contains("changed or vanished during the run"), result.err)
        assertEquals(before, bytes(published()))
        song("old0.mp3")
        song("old1.mp3")
        Files.delete(pub.resolve("state/profiles-v1.jsonl"))
        assertEquals(0, publish(deleting, allowShrink = true).code)
    }

    @Test
    fun `a second run with nothing new leaves the published files alone`() {
        song("a.mp3")
        publish()
        val old = FileTime.fromMillis(1_000L)
        published().forEach { Files.setLastModifiedTime(it, old) }
        val before = bytes(published())
        now += 60_000L

        val result = publish()

        assertTrue(result.text.contains("No changes"), result.text)
        published().forEach { assertEquals(old, Files.getLastModifiedTime(it)) }
        assertEquals(before, bytes(published()))
    }

    @Test
    fun `a held lock exits quietly and changes nothing`() {
        song("a.mp3")
        Files.createDirectories(pub.resolve("state"))
        FileChannel.open(pub.resolve("state/lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { held ->
            held.lock().use {
                val result = publish()

                assertEquals(0, result.code)
                assertTrue(result.text.contains("holds the lock"), result.text)
            }
        }
        assertEquals(listOf<Any?>(null, null, null), bytes(published()))
        assertFalse(Files.exists(pub.resolve("state/profiles-v1.jsonl")))
    }

    @Test
    fun `the publish options take the flag anywhere`() {
        val options = PublishOptions.parse(listOf("--allow-shrink", "--root", "r", "--out", "o", "--threads", "2"))

        assertTrue(options.allowShrink)
        assertEquals(2, options.threads)
        assertFalse(PublishOptions.parse(listOf("--root", "r", "--out", "o")).allowShrink)
        assertThrows(UsageException::class.java) { PublishOptions.parse(listOf("--root", "r")) }
        assertThrows(
            UsageException::class.java,
        ) { PublishOptions.parse(listOf("--root", "r", "--out", "o", "--x", "1")) }
    }

    private companion object {
        const val RATE = 22_050
        const val SECONDS = 4
    }
}
