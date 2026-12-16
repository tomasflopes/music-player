package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.core.analysis.ExportHeader
import dev.tomasflopes.musicplayer.core.analysis.ExportRecord
import dev.tomasflopes.musicplayer.core.analysis.PcmSource
import dev.tomasflopes.musicplayer.core.analysis.ProfileExportCodec
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import dev.tomasflopes.musicplayer.core.sync.Manifest
import dev.tomasflopes.musicplayer.core.sync.ManifestCodec
import dev.tomasflopes.musicplayer.core.sync.ManifestFile
import dev.tomasflopes.musicplayer.core.sync.ManifestFormatException
import java.io.IOException
import java.io.PrintStream
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/** What an earlier publish left: `null` when it never ran. */
private class Previous(
    val manifest: Manifest?,
    val firstSeen: Map<String, Long>?,
)

/** The run is stopped, nothing published. */
private class Refusal(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * `analyser publish`: analyses new songs and writes `manifest.json` and `profiles.jsonl` for other devices
 * (ADR 0117, 0118, 0119). Every run is safe to repeat; a run that changes nothing leaves the published files alone.
 */
class PublishCommand(
    source: PcmSource,
    private val profiler: SoundProfiler,
    private val tools: ToolsCheck,
    private val clock: () -> Long,
    private val out: PrintStream,
    private val config: PublishConfig = PublishConfig(),
) {
    private val analyser = SongAnalyser(source, profiler, out)

    fun run(options: PublishOptions): Int =
        try {
            Files.createDirectories(options.out.resolve(STATE))
            FileChannel
                .open(options.out.resolve(STATE).resolve("lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
                .use { channel -> locked(channel, options) }
        } catch (e: Refusal) {
            System.err.println(e.message)
            1
        }

    private fun locked(
        channel: FileChannel,
        options: PublishOptions,
    ): Int {
        val lock: FileLock? =
            try {
                channel.tryLock()
            } catch (ignored: OverlappingFileLockException) {
                null
            }
        if (lock == null) {
            out.println("Another publish holds the lock on ${options.out}; nothing done")
            return 0
        }
        lock.use { publish(options) }
        return 0
    }

    private fun publish(options: PublishOptions) {
        val hint =
            options.root
                .toAbsolutePath()
                .normalize()
                .fileName
                ?.toString()
                .orEmpty()
        val found = scan(options.root)
        val previous = guard(options, found.size)
        val working = options.out.resolve(STATE).resolve("profiles-v${profiler.version}.jsonl")
        val (analysed, outcome) = analyse(options, found, working, hint)
        val now = clock()
        val seen = firstSeen(found.values, previous.firstSeen, now)
        val stable =
            found.filter { (key, snapshot) ->
                key !in outcome.changed && Snapshot.of(key, snapshot.file) == snapshot
            }
        guardStable(options, previous.manifest, found.size, stable.size)
        val manifest = manifestOf(now, hint, stable.values, seen)
        val records = ProfileExportCodec.read(Files.readAllLines(working)).records.associateBy { it.path }
        val profiles = profilesText(hint, stable.values, records)

        AtomicFiles.writeIfChanged(options.out.resolve(STATE).resolve("first-seen.json"), FirstSeenFile.write(seen))
        val profilesChanged = AtomicFiles.writeIfChanged(options.out.resolve("profiles.jsonl"), profiles)
        // An equal manifest (ignoring generated_at) is not rewritten: devices must not fetch the same data again.
        val manifestChanged =
            previous.manifest?.copy(generatedAt = 0) != manifest.copy(generatedAt = 0) &&
                AtomicFiles.writeIfChanged(options.out.resolve("manifest.json"), ManifestCodec.write(manifest))
        summary(stable.size, analysed, outcome.failures, found.keys - stable.keys, manifestChanged || profilesChanged)
    }

    private fun scan(root: Path): Map<String, Snapshot> {
        if (!Files.isDirectory(root)) throw Refusal("Not a folder: $root")
        val found = Mp3Finder.find(root).mapNotNull { (key, file) -> Snapshot.of(key, file) }.associateBy { it.key }
        if (found.isEmpty()) throw Refusal("No .mp3 files under $root")
        return found
    }

    /** Refuses before anything is analysed or written: a shrunk library, a state file that cannot be read. */
    private fun guard(
        options: PublishOptions,
        count: Int,
    ): Previous {
        val manifest = readManifest(options.out.resolve("manifest.json"))
        if (shrunk(options, manifest, count)) {
            throw Refusal(
                "Found $count songs, the last publish had ${manifest?.files?.size} " +
                    "(below ${config.minKeptPercent} %). Is the drive mounted? Use --allow-shrink if this is right.",
            )
        }
        return Previous(manifest, readFirstSeen(options.out.resolve(STATE).resolve("first-seen.json")))
    }

    /** The same checks again after the run, on the songs that stayed the same, before anything is written. */
    private fun guardStable(
        options: PublishOptions,
        manifest: Manifest?,
        found: Int,
        stable: Int,
    ) {
        if (stable > 0 && !shrunk(options, manifest, stable)) return
        throw Refusal(
            "Files changed or vanished during the run: $stable of $found songs are still the same, the last publish " +
                "had ${manifest?.files?.size ?: 0}. Nothing published. Is the drive mounted? Run again when it is.",
        )
    }

    private fun shrunk(
        options: PublishOptions,
        manifest: Manifest?,
        count: Int,
    ): Boolean =
        manifest != null && !options.allowShrink && count * PERCENT < manifest.files.size * config.minKeptPercent

    private fun readManifest(path: Path): Manifest? {
        if (!Files.exists(path)) return null
        return try {
            ManifestCodec.read(Files.readString(path))
        } catch (e: ManifestFormatException) {
            throw Refusal("$path cannot be read, so it is not replaced: ${e.message}", e)
        } catch (e: IOException) {
            throw Refusal("$path cannot be read, so it is not replaced: ${e.message}", e)
        }
    }

    private fun readFirstSeen(path: Path): Map<String, Long>? =
        try {
            FirstSeenFile.read(path)
        } catch (e: IllegalStateException) {
            throw Refusal("${e.message}, so it is not replaced", e)
        }

    private fun analyse(
        options: PublishOptions,
        found: Map<String, Snapshot>,
        working: Path,
        hint: String,
    ): Pair<Int, AnalysisOutcome> =
        ProfileFile(working, profiler.version, hint).use { file ->
            val done = file.open()
            val todo = found.values.sortedBy { it.key }.filter { done[it.key] != it.size }
            out.println("Found ${found.size} files, ${found.size - todo.size} already done, ${todo.size} to analyse")
            if (todo.isNotEmpty()) tools.problem()?.let { throw Refusal(it) }
            val outcome = analyser.analyse(todo.map { it.key to it.file }, file, options.threads)
            (todo.size - outcome.failures.size - outcome.changed.size) to outcome
        }

    /** First publish: the file's own modified time (capped at now), or the whole library would look new. */
    private fun firstSeen(
        found: Collection<Snapshot>,
        known: Map<String, Long>?,
        now: Long,
    ): Map<String, Long> =
        known.orEmpty() +
            found.associate { snapshot ->
                snapshot.key to
                    (known?.get(snapshot.key) ?: if (known == null) minOf(snapshot.modifiedMs, now) else now)
            }

    private fun manifestOf(
        now: Long,
        hint: String,
        stable: Collection<Snapshot>,
        seen: Map<String, Long>,
    ): Manifest =
        Manifest(
            generatedAt = now,
            profilerVersion = profiler.version,
            musicRoot = hint,
            files =
                stable.sortedBy { it.key }.map {
                    ManifestFile(
                        it.key,
                        it.size,
                        it.modifiedMs,
                        seen.getValue(it.key),
                    )
                },
        )

    /** Header, then published songs with a profile of their current size. The last line of a path wins. */
    private fun profilesText(
        hint: String,
        stable: Collection<Snapshot>,
        records: Map<String, ExportRecord>,
    ): String =
        (
            listOf(ProfileExportCodec.headerLine(ExportHeader(profiler.version, hint))) +
                stable
                    .sortedBy { it.key }
                    .mapNotNull { snapshot -> records[snapshot.key]?.takeIf { it.size == snapshot.size } }
                    .map { ProfileExportCodec.songLine(it) }
        ).joinToString("\n", postfix = "\n")

    private fun summary(
        published: Int,
        analysed: Int,
        failures: List<String>,
        leftOut: Set<String>,
        changed: Boolean,
    ) {
        out.println("Songs $published, newly analysed $analysed, failed ${failures.size}, left out ${leftOut.size}")
        failures.sorted().forEach { out.println("  failed: $it") }
        leftOut.sorted().forEach { out.println("  left out (changed during the run, next run takes it): $it") }
        out.println(if (changed) "Published" else "No changes")
    }

    private companion object {
        const val STATE = "state"
        const val PERCENT = 100
    }
}
