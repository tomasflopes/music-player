package dev.tomasflopes.musicplayer.core.sync

import dev.tomasflopes.musicplayer.core.sync.SyncDecision.Plan
import dev.tomasflopes.musicplayer.core.sync.SyncDecision.Refused
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

class SyncPlannerTest {
    private fun song(
        path: String,
        size: Long = 10L,
        modifiedMs: Long = 1L,
    ) = ManifestFile(path, size, modifiedMs, 0L)

    private fun manifest(files: List<ManifestFile>) = Manifest(0L, 1, "Music", files)

    private fun decide(
        files: List<ManifestFile>,
        local: List<LocalFile> = emptyList(),
        synced: List<SyncedFile> = emptyList(),
        kept: Set<String> = emptySet(),
        allowShrink: Boolean = false,
    ) = SyncPlanner().plan(SyncInput(manifest(files), local, synced, kept, allowShrink))

    private fun plan(
        files: List<ManifestFile>,
        local: List<LocalFile> = emptyList(),
        synced: List<SyncedFile> = emptyList(),
        kept: Set<String> = emptySet(),
    ) = decide(files, local, synced, kept) as Plan

    private fun synced(
        path: String,
        size: Long = 10L,
        modifiedMs: Long = 1L,
    ) = SyncedFile(path, size, modifiedMs)

    private fun songs(count: Int) = (1..count).map { song("$it.mp3") }

    private fun nfd(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)

    private fun nfc(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC)

    @Test
    fun `a song missing from the phone is downloaded, even when synced before`() {
        val result = plan(listOf(song("a.mp3"), song("b.mp3", 7L)), synced = listOf(synced("a.mp3")))

        assertEquals(listOf(song("a.mp3"), song("b.mp3", 7L)), result.downloads)
        assertEquals(17L, result.bytesToFetch)
    }

    @Test
    fun `another size is replaced`() {
        val result = plan(listOf(song("a.mp3", 12L)), listOf(LocalFile("a.mp3", 10L)))

        assertEquals(listOf(MatchedFile(song("a.mp3", 12L), "a.mp3")), result.replaces)
        assertEquals(12L, result.bytesToFetch)
        assertEquals(emptyList<ManifestFile>(), result.downloads)
    }

    @Test
    fun `a retag with the same size is one replace`() {
        val file = song("a.mp3", modifiedMs = 2L)
        val result = plan(listOf(file), listOf(LocalFile("a.mp3", 10L)), listOf(synced("a.mp3")))

        assertEquals(listOf(MatchedFile(file, "a.mp3")), result.replaces)
        assertEquals(emptyList<MatchedFile>(), result.unchanged)
    }

    @Test
    fun `the same size and modified time is unchanged`() {
        val result = plan(listOf(song("a.mp3")), listOf(LocalFile("a.mp3", 10L)), listOf(synced("a.mp3")))

        assertEquals(listOf(MatchedFile(song("a.mp3"), "a.mp3")), result.unchanged)
        assertEquals(0L, result.bytesToFetch)
        assertEquals(false, result.needsConfirmation)
    }

    @Test
    fun `the first sync of an identical library fetches nothing but needs confirmation`() {
        val result = plan(songs(3), songs(3).map { LocalFile(it.path, it.size) })

        assertEquals(3, result.unchanged.size)
        assertEquals(0L, result.bytesToFetch)
        assertEquals(true, result.needsConfirmation)
    }

    @Test
    fun `a song only on the phone is listed for review`() {
        val result = plan(listOf(song("a.mp3")), listOf(LocalFile("z.mp3", 1L), LocalFile("b.mp3", 1L)))

        assertEquals(listOf(LocalFile("b.mp3", 1L), LocalFile("z.mp3", 1L)), result.phoneOnly)
    }

    @Test
    fun `a kept song is not listed for review and goes stale once the server has it`() {
        val local = listOf(LocalFile("mine.mp3", 10L))

        val before = plan(listOf(song("a.mp3")), local, kept = setOf("mine.mp3"))
        assertEquals(local, before.kept)
        assertEquals(emptyList<LocalFile>(), before.phoneOnly)
        assertEquals(emptyList<String>(), before.staleKept)

        val after = plan(listOf(song("mine.mp3")), local, kept = setOf("mine.mp3", "gone.mp3"))
        assertEquals(emptyList<LocalFile>(), after.kept)
        assertEquals(listOf("gone.mp3", "mine.mp3"), after.staleKept)
    }

    @Test
    fun `synced paths the server no longer lists are forgotten`() {
        val last = listOf(synced("z.mp3"), synced("A.mp3"), synced("b.mp3"))
        val result = decide(listOf(song("a.mp3")), synced = last, allowShrink = true) as Plan

        assertEquals(listOf("b.mp3", "z.mp3"), result.forget)
    }

    @Test
    fun `a rename on the server is one download and one phone only`() {
        val result = plan(listOf(song("new.mp3")), listOf(LocalFile("old.mp3", 10L)), listOf(synced("old.mp3")))

        assertEquals(listOf(song("new.mp3")), result.downloads)
        assertEquals(listOf(LocalFile("old.mp3", 10L)), result.phoneOnly)
        assertEquals(listOf("old.mp3"), result.forget)
    }

    @Test
    fun `an NFD phone path matches and keeps its spelling`() {
        val published = nfc("Nós.mp3")
        val result = plan(listOf(song(published)), listOf(LocalFile(nfd(published), 10L)), listOf(synced(published)))

        assertEquals(listOf(MatchedFile(song(nfc("Nós.mp3")), nfd("Nós.mp3"))), result.unchanged)
        assertEquals(emptyList<LocalFile>(), result.phoneOnly)
    }

    @Test
    fun `a case only difference is one file`() {
        val same = plan(listOf(song("A.mp3")), listOf(LocalFile("a.mp3", 10L)), listOf(synced("a.mp3")))
        assertEquals(listOf(MatchedFile(song("A.mp3"), "a.mp3")), same.unchanged)
        assertEquals(emptyList<LocalFile>(), same.phoneOnly)
        assertEquals(emptyList<String>(), same.forget)

        val other = plan(listOf(song("A.mp3", 11L)), listOf(LocalFile("a.mp3", 10L)))
        assertEquals(listOf(MatchedFile(song("A.mp3", 11L), "a.mp3")), other.replaces)
        assertEquals(emptyList<ManifestFile>(), other.downloads)
        assertEquals(emptyList<LocalFile>(), other.phoneOnly)
    }

    @Test
    fun `an exact match wins and the second local file is phone only`() {
        val result = plan(listOf(song("a.mp3")), listOf(LocalFile("A.mp3", 10L), LocalFile("a.mp3", 10L)))

        assertEquals(listOf(MatchedFile(song("a.mp3"), "a.mp3")), result.unchanged)
        assertEquals(listOf(LocalFile("A.mp3", 10L)), result.phoneOnly)
    }

    @Test
    fun `an empty manifest is refused even when shrinking is allowed`() {
        assertEquals(
            Refused(Refused.Reason.EMPTY_MANIFEST, 0, 1),
            decide(emptyList(), synced = listOf(synced("a.mp3")), allowShrink = true),
        )
    }

    @Test
    fun `below 90 percent of the last sync is refused unless allowed`() {
        val last = songs(100).map { synced(it.path) }

        assertEquals(100, (decide(songs(90), synced = last) as Plan).let { it.downloads.size + it.forget.size })
        assertEquals(Refused(Refused.Reason.SHRUNK, 89, 100), decide(songs(89), synced = last))
        assertEquals(89, (decide(songs(89), synced = last, allowShrink = true) as Plan).downloads.size)
    }

    @Test
    fun `manifest paths equal ignoring case are refused`() {
        assertEquals(
            Refused(Refused.Reason.PATHS_COLLIDE, 2, 0),
            decide(listOf(song("a.mp3"), song("A.mp3"))),
        )
    }

    @Test
    fun `more than 200 replaces need confirmation`() {
        fun replacing(count: Int) =
            plan(
                songs(count).map { it.copy(modifiedMs = 2L) },
                songs(count).map { LocalFile(it.path, it.size) },
                songs(count).map { synced(it.path) },
            )

        assertEquals(false, replacing(200).needsConfirmation)
        assertEquals(true, replacing(201).needsConfirmation)
    }

    private fun Random.name(): String {
        val stem = listOf("a", "b", "nós", "été", "x/ñ").random(this) + nextInt(4)
        val cased = if (nextBoolean()) stem.uppercase(Locale.ROOT) else stem
        return if (nextBoolean()) nfd("$cased.mp3") else nfc("$cased.mp3")
    }

    private fun Random.library(): SyncInput {
        fun names() = List(nextInt(15)) { name() }
        val files =
            names()
                .distinctBy { nfc(it).lowercase(Locale.ROOT) }
                .map { song(nfc(it), nextLong(1, 3), nextLong(1, 3)) }
                .ifEmpty { listOf(song("only.mp3")) }
        return SyncInput(
            manifest(files),
            names().distinct().map { LocalFile(it, nextLong(1, 3)) },
            names().distinct().map { synced(it, nextLong(1, 3), nextLong(1, 3)) },
            names().toSet(),
            allowShrink = true,
        )
    }

    @Test
    fun `every file lands in exactly one list, whatever the input order`() {
        val random = Random(9)
        repeat(500) {
            val input = random.library()
            val result = SyncPlanner().plan(input) as Plan
            val matched = result.unchanged + result.replaces

            assertEquals(
                input.local.map { it.path }.sorted(),
                (matched.map { it.localPath } + (result.phoneOnly + result.kept).map { it.path }).sorted(),
            )
            assertEquals(
                input.manifest.files
                    .map { it.path }
                    .sorted(),
                (result.downloads + matched.map { it.file }).map { it.path }.sorted(),
            )
            val shuffled =
                input.copy(
                    manifest = manifest(input.manifest.files.shuffled(random)),
                    local = input.local.shuffled(random),
                    synced = input.synced.shuffled(random),
                    kept = input.kept.shuffled(random).toSet(),
                )
            assertEquals(result, SyncPlanner().plan(shuffled))
        }
    }
}
