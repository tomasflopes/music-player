package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlin.coroutines.resume

internal fun writeSynced(
    file: File,
    content: SpikeContent,
) = FileOutputStream(file).use {
    content.writeTo(it)
    it.fd.sync()
}

/** Waits until MediaStore has read [path]. */
internal suspend fun Context.scan(path: String) =
    suspendCancellableCoroutine { done ->
        MediaScannerConnection.scanFile(this, arrayOf(path), null) { _, _ -> done.resume(Unit) }
    }

/** `java.io.File` with all files access: write `<name>.partial`, sync, rename over the target. */
class AllFilesCandidate
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val folder: SpikeFolder,
    ) : StoppableCandidate {
        override val id = "all-files"

        override fun access(): AccessState =
            if (Environment.isExternalStorageManager()) {
                AccessState.Ready
            } else {
                AccessState.NeedsScreen(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                    "All files access",
                )
            }

        override suspend fun consentFor(batch: WriteBatch): IntentSender? = null

        override suspend fun add(
            path: String,
            content: SpikeContent,
        ) = replace(path, content)

        override suspend fun replace(
            path: String,
            content: SpikeContent,
        ) = replaceStopping(path, content) {}

        override suspend fun replaceStopping(
            path: String,
            content: SpikeContent,
            between: suspend () -> Unit,
        ) = withContext(Dispatchers.IO) {
            val partial = file("$path.partial")
            partial.parentFile?.mkdirs()
            writeSynced(partial, content)
            between()
            val target = file(path)
            check(file("$path.partial").renameTo(target)) { "File.renameTo returned false" }
            // A rename leaves the row pending, without size or duration, until something scans the file.
            // Without this the scan after a replace keeps the old row's DATE_MODIFIED.
            check(target.setLastModified(System.currentTimeMillis())) { "setLastModified returned false" }
            context.scan(target.path)
        }

        override suspend fun delete(path: String) =
            withContext(Dispatchers.IO) {
                val file = file(path)
                check(!file.exists() || file.delete()) { "File.delete returned false" }
            }

        private fun file(path: String) = folder.file(Environment.getExternalStorageDirectory(), path)
    }
