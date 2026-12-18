package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PartialRecoveryTest {
    private val manifest = Manifest(0, 1, "Music", listOf(ManifestFile("a/x.mp3", 100, 7, 1)))

    private fun plan(p: PartialFile) = PartialRecovery.plan(listOf(p), manifest).single()

    private fun partial(
        size: Long,
        version: Long = 7,
        path: String = "a/x.mp3",
    ) = PartialFile(path, version, size)

    @Test
    fun `full size same version commits`() = assertEquals(RecoveryStep.Commit(partial(100)), plan(partial(100)))

    @Test
    fun `smaller same version resumes from its size`() =
        assertEquals(RecoveryStep.Resume(partial(40), 40), plan(partial(40)))

    @Test
    fun `empty partial of the right version resumes from zero`() =
        assertEquals(RecoveryStep.Resume(partial(0), 0), plan(partial(0)))

    @Test
    fun `larger is discarded`() = assertEquals(RecoveryStep.Discard(partial(101)), plan(partial(101)))

    @Test
    fun `other version is discarded even at the same size`() =
        assertEquals(RecoveryStep.Discard(partial(100, version = 6)), plan(partial(100, version = 6)))

    @Test
    fun `path not in manifest is discarded`() =
        assertEquals(RecoveryStep.Discard(partial(5, path = "b.mp3")), plan(partial(5, path = "b.mp3")))
}
