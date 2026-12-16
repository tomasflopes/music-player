package dev.tomasflopes.musicplayer.debug.writespike

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.text.Normalizer

class SpikeFolderTest {
    private val folder = SpikeFolder()

    private fun rejected(block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { block() }
    }

    @Test
    fun `rejects absolute, empty, dot and empty segments and the folder itself`() {
        listOf(
            "",
            "/a.mp3",
            "/sdcard/Music/zz-sync-spike/a.mp3",
            ".",
            "..",
            "./a.mp3",
            "../a.mp3",
            "names/../../a.mp3",
            "names/./a.mp3",
            "names//a.mp3",
            "names/",
        ).forEach { path -> rejected { folder.check(path) } }
    }

    @Test
    fun `rejects storage paths outside the folder`() {
        listOf(
            "Music/a.mp3",
            "Music/zz-sync-spike",
            "Music/zz-sync-spike/",
            "Music/zz-sync-spike-2/x.mp3",
            "Music/zz-sync-spike/../x.mp3",
            "/Music/zz-sync-spike/x.mp3",
            "Download/zz-sync-spike/x.mp3",
        ).forEach { path -> rejected { folder.checkStoragePath(path) } }
    }

    @Test
    fun `rejects a file whose canonical path leaves the folder`(
        @TempDir storage: File,
    ) {
        val outside = File(storage, "outside").apply { mkdirs() }
        val spike = File(storage, "Music/zz-sync-spike").apply { mkdirs() }
        Files.createSymbolicLink(File(spike, "link").toPath(), outside.toPath())

        rejected { folder.file(storage, "link/a.mp3") }
    }

    @Test
    fun `rejects a spike folder that is itself a link elsewhere`(
        @TempDir storage: File,
    ) {
        val outside = File(storage, "outside").apply { mkdirs() }
        File(storage, "Music").mkdirs()
        Files.createSymbolicLink(File(storage, "Music/zz-sync-spike").toPath(), outside.toPath())

        rejected { folder.file(storage, "a.mp3") }
    }

    @Test
    fun `accepts odd names and never changes them`(
        @TempDir storage: File,
    ) {
        val accented = "names/05 Nós e Ação.mp3"
        listOf(
            "names/02 Balas Perdidas #2.mp3",
            "names/04 Que é isto?.mp3",
            "names/03 100% Molho.mp3",
            Normalizer.normalize(accented, Normalizer.Form.NFC),
            Normalizer.normalize(accented, Normalizer.Form.NFD),
            "names/07 Odd ending.mP3",
            "names/12 ...mp3",
        ).forEach { path ->
            assertEquals("Music/zz-sync-spike/$path", folder.check(path))
            assertEquals(path, folder.checkStoragePath("Music/zz-sync-spike/$path"))
            assertEquals(File(storage.canonicalFile, "Music/zz-sync-spike/$path").path, folder.file(storage, path).path)
        }
    }
}
