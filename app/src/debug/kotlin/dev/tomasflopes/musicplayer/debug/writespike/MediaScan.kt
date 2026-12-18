package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.media.MediaScannerConnection
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Waits until MediaStore has read [path]. */
internal suspend fun Context.scan(path: String) =
    suspendCancellableCoroutine { done ->
        MediaScannerConnection.scanFile(this, arrayOf(path), null) { _, _ -> done.resume(Unit) }
    }
