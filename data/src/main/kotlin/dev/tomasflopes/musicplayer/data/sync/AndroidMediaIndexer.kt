package dev.tomasflopes.musicplayer.data.sync

import android.content.Context
import android.media.MediaScannerConnection
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.IndexResult
import dev.tomasflopes.musicplayer.core.sync.MediaIndexer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * [MediaIndexer] over `MediaScannerConnection.scanFile` (ADR 0127). A path is read against the primary volume's
 * root, `/storage/emulated/0/<relative path>/`, derived from the picked tree as in [MediaStoreFilesInventory]. A
 * missing file is scanned too: the scanner drops its row. [base] is the writer's sub-folder (the debug screen).
 */
class AndroidMediaIndexer(
    private val context: Context,
    private val settings: SettingsRepository,
    private val base: String = "",
    private val timeoutMs: Long = TIMEOUT_MS,
) : MediaIndexer {
    override suspend fun refresh(path: String): IndexResult {
        val root = settings.musicRoot.first()
        return when {
            root == null -> IndexResult.Failed("no music folder")
            root.volumeName != PRIMARY -> IndexResult.NotSupported
            else -> scan(listOf(PRIMARY_ROOT, root.relativePath.trim('/'), base.trim('/'), path))
        }
    }

    private suspend fun scan(parts: List<String>): IndexResult {
        val absolute = parts.filter { it.isNotEmpty() }.joinToString("/")
        val done =
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    MediaScannerConnection.scanFile(context, arrayOf(absolute), null) { _, _ ->
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        return if (done ==
            null
        ) {
            IndexResult.Failed("scan did not answer in ${timeoutMs / MS} s")
        } else {
            IndexResult.Indexed
        }
    }

    private companion object {
        const val PRIMARY = "external_primary"
        const val PRIMARY_ROOT = "/storage/emulated/0"
        const val TIMEOUT_MS = 30_000L
        const val MS = 1000L
    }
}
