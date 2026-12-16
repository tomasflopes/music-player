package dev.tomasflopes.musicplayer.debug.writespike

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

/**
 * MediaStore with one write or delete request per batch. [manage] is the variant that holds `MANAGE_MEDIA` and
 * `ACCESS_MEDIA_LOCATION`, so that the requests show no dialog.
 */
class MediaCandidate(
    private val context: Context,
    private val folder: SpikeFolder,
    private val rows: MediaRows,
    private val manage: Boolean,
) : WriteCandidate,
    RenameProbe {
    override val id = if (manage) "media-manage" else "media-request"
    private val resolver = context.contentResolver

    override fun access(): AccessState {
        val manages = MediaStore.canManageMedia(context)
        val location = Manifest.permission.ACCESS_MEDIA_LOCATION
        return when {
            Environment.isExternalStorageManager() -> AccessState.Blocked("all files access is on")
            !manage && manages -> AccessState.Blocked("MANAGE_MEDIA is on")
            !manage -> AccessState.Ready
            !manages ->
                AccessState.NeedsScreen(
                    Intent(
                        Settings.ACTION_REQUEST_MANAGE_MEDIA,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                    "Media management",
                )
            context.checkSelfPermission(location) != PackageManager.PERMISSION_GRANTED ->
                AccessState.NeedsScreen(permissionRequest(location), "ACCESS_MEDIA_LOCATION")
            else -> AccessState.Ready
        }
    }

    /** The intent `ComponentActivity` turns into a runtime permission request. */
    private fun permissionRequest(permission: String) =
        Intent("androidx.activity.result.contract.action.REQUEST_PERMISSIONS")
            .putExtra("androidx.activity.result.contract.extra.PERMISSIONS", arrayOf(permission))

    override suspend fun consentFor(batch: WriteBatch): IntentSender? =
        withContext(Dispatchers.IO) {
            val uris = batch.paths.mapNotNull { rows.find(it)?.uri }.onEach(rows::guard)
            when {
                uris.isEmpty() -> null
                batch.kind == WriteBatch.Kind.REPLACE ->
                    MediaStore.createWriteRequest(resolver, uris).intentSender
                else -> MediaStore.createDeleteRequest(resolver, uris).intentSender
            }
        }

    override suspend fun add(
        path: String,
        content: SpikeContent,
    ) = withContext(Dispatchers.IO) {
        val full = folder.check(path)
        val name = full.substringAfterLast('/')
        val values =
            ContentValues().apply {
                put(MediaColumns.RELATIVE_PATH, full.substringBeforeLast('/') + "/")
                put(MediaColumns.DISPLAY_NAME, name)
                put(MediaColumns.MIME_TYPE, "audio/mpeg")
                put(MediaColumns.IS_PENDING, 1)
            }
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = checkNotNull(resolver.insert(collection, values)) { "insert returned null" }
        write(uri, "w", content)
        rows.guard(uri)
        resolver.update(uri, ContentValues().apply { put(MediaColumns.IS_PENDING, 0) }, null, null)
        val final = displayName(uri)
        check(final == name) { "Final name is '$final', asked for '$name'" }
    }

    override suspend fun replace(
        path: String,
        content: SpikeContent,
    ) = withContext(Dispatchers.IO) { write(uriOf(path), "rwt", content) }

    override suspend fun delete(path: String) =
        withContext(Dispatchers.IO) {
            val uri = rows.find(path)?.uri ?: return@withContext
            rows.guard(uri)
            check(resolver.delete(uri, null, null) == 1) { "delete removed no row" }
        }

    override suspend fun probeRename(
        path: String,
        content: SpikeContent,
    ): String =
        withContext(Dispatchers.IO) {
            val partial = file("$path.partial")
            try {
                writeSynced(partial, content)
                val target = file(path)
                check(file("$path.partial").renameTo(target)) { "File.renameTo returned false" }
                "ok"
            } finally {
                if (partial.exists()) file("$path.partial").delete()
            }
        }

    private fun file(path: String) = folder.file(Environment.getExternalStorageDirectory(), path)

    private fun uriOf(path: String): Uri = checkNotNull(rows.find(path)?.uri) { "No MediaStore media row" }

    private fun write(
        uri: Uri,
        mode: String,
        content: SpikeContent,
    ) {
        rows.guard(uri)
        checkNotNull(resolver.openFileDescriptor(uri, mode)).use { descriptor ->
            FileOutputStream(descriptor.fileDescriptor).use {
                content.writeTo(it)
                it.fd.sync()
            }
        }
    }

    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(MediaColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
}
