package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

internal fun writeSynced(
    file: File,
    content: SpikeContent,
) = FileOutputStream(file).use {
    content.writeTo(it)
    it.fd.sync()
}

/** `java.io.File` with all files access: write `<name>.partial`, sync, rename over the target. */
class AllFilesCandidate
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val folder: SpikeFolder,
    ) : WriteCandidate {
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
        ) = withContext(Dispatchers.IO) {
            val partial = file("$path.partial")
            partial.parentFile?.mkdirs()
            writeSynced(partial, content)
            val target = file(path)
            check(file("$path.partial").renameTo(target)) { "File.renameTo returned false" }
        }

        override suspend fun delete(path: String) =
            withContext(Dispatchers.IO) {
                val file = file(path)
                check(!file.exists() || file.delete()) { "File.delete returned false" }
            }

        private fun file(path: String) = folder.file(Environment.getExternalStorageDirectory(), path)
    }
