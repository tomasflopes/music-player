package dev.tomasflopes.musicplayer.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import dev.tomasflopes.musicplayer.core.artistimage.NetworkKind
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.FreeSpace
import dev.tomasflopes.musicplayer.core.sync.LibraryRefresh
import dev.tomasflopes.musicplayer.core.sync.NetworkCheck
import dev.tomasflopes.musicplayer.core.sync.NetworkState
import dev.tomasflopes.musicplayer.data.artistimage.networkKind
import dev.tomasflopes.musicplayer.data.scan.WorkManagerScanController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/** Maps the shared [networkKind] (also used for artist photos) to the sync vocabulary. */
class AndroidNetworkCheck(
    private val connectivity: ConnectivityManager,
) : NetworkCheck {
    override fun current(): NetworkState =
        when (connectivity.networkKind()) {
            NetworkKind.NONE -> NetworkState.NONE
            NetworkKind.METERED -> NetworkState.METERED
            NetworkKind.UNMETERED -> NetworkState.UNMETERED
        }
}

/** Free bytes on the volume of the music root, or on the primary external storage with no root. */
class StatFsFreeSpace(
    private val context: Context,
    private val settings: SettingsRepository,
) : FreeSpace {
    override suspend fun bytesAvailable(): Long {
        val volumeName = settings.musicRoot.first()?.volumeName
        return withContext(Dispatchers.IO) { StatFs(directoryOf(volumeName).path).availableBytes }
    }

    private fun directoryOf(volumeName: String?): File {
        val volumes = context.getSystemService(StorageManager::class.java).storageVolumes
        val volume = volumes.firstOrNull { it.mediaStoreVolumeName == volumeName }
        return volume?.directory ?: Environment.getExternalStorageDirectory()
    }
}

class WorkManagerLibraryRefresh(
    private val controller: WorkManagerScanController,
) : LibraryRefresh {
    override suspend fun scanAndWait() = controller.requestAndAwait()

    override fun request() = controller.requestScan()
}
