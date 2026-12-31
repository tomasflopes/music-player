package dev.tomasflopes.musicplayer.data.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.tomasflopes.musicplayer.core.sync.FreeSpace
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.LibrarySourceFactory
import dev.tomasflopes.musicplayer.core.sync.LibrarySync
import dev.tomasflopes.musicplayer.core.sync.NetworkCheck
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.ProgressThrottle
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.ServerAddress
import dev.tomasflopes.musicplayer.core.sync.StopReason
import dev.tomasflopes.musicplayer.core.sync.SyncConfig
import dev.tomasflopes.musicplayer.core.sync.SyncDecision
import dev.tomasflopes.musicplayer.core.sync.SyncOutcome
import dev.tomasflopes.musicplayer.core.sync.SyncPreflight
import dev.tomasflopes.musicplayer.core.sync.SyncProgress
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncRequest
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatusStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One sync run (ADR 0133). No WorkManager constraints: the worker checks network and storage itself and saves one
 * message per cause. It never retries, and never deletes a song.
 */
@HiltWorker
class SyncWorker
    @AssistedInject
    constructor(
        @Assisted private val context: Context,
        @Assisted params: WorkerParameters,
        private val settings: SyncSettingsStore,
        private val tokens: SyncTokenStore,
        private val network: NetworkCheck,
        private val freeSpace: FreeSpace,
        private val sync: LibrarySync,
        private val sources: LibrarySourceFactory,
        private val status: SyncStatusStore,
        private val config: SyncConfig,
    ) : CoroutineWorker(context, params) {
        private fun now() = System.currentTimeMillis()

        private var lastProgress: SyncProgress? = null

        override suspend fun doWork(): Result {
            startForeground()
            val token = tokens.read()
            val s = settings.settings.first()
            val blocked =
                SyncPreflight.blocked(s, token != null, network.current())
                    ?: freeSpace.bytesAvailable().takeIf { it < config.spareBytes }?.let {
                        SyncReport(ReportKind.STORAGE_LOW, available = it)
                    }
            if (blocked != null) {
                // The pending question stays: the owner can answer it once the cause is gone.
                status.save(LastRun(now(), blocked), status.pending.first())
                return Result.success()
            }
            val request =
                SyncRequest(inputData.getString(CONFIRMED_MANIFEST), inputData.getString(ALLOW_SHRINK_FOR))
            return try {
                val outcome = run(checkNotNull(s.baseUrl), checkNotNull(token), request)
                status.save(LastRun(now(), SyncReport.of(outcome, lastProgress)), pendingOf(outcome))
                Result.success()
            } catch (e: CancellationException) {
                val report = stoppedReport(stopReason, lastProgress)
                withContext(NonCancellable) { status.save(LastRun(now(), report), null) }
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                Log.e(TAG, "sync crashed", e)
                val crashed = SyncReport.crashed(e)
                val safe = crashed.copy(message = crashed.message?.replace(checkNotNull(token), "<hidden>"))
                status.save(LastRun(now(), safe), null)
                Result.failure()
            }
        }

        private suspend fun run(
            baseUrl: String,
            token: String,
            request: SyncRequest,
        ): SyncOutcome =
            coroutineScope {
                val updates = Channel<SyncProgress>(Channel.CONFLATED)
                val throttle = ProgressThrottle()
                val consumer =
                    launch {
                        for (p in updates) {
                            setProgress(p.toData())
                            startForeground(p)
                        }
                    }
                try {
                    sync.run(sources.create(ServerAddress(baseUrl, token)), request) { p ->
                        lastProgress = p
                        if (throttle.shouldEmit(now(), p)) updates.trySend(p)
                    }
                } finally {
                    updates.close()
                    consumer.join()
                }
            }

        private fun pendingOf(outcome: SyncOutcome): PendingDecision? {
            if (outcome is SyncOutcome.NeedsConfirmation) {
                return PendingDecision.Confirm(
                    outcome.summary,
                    outcome.reasons,
                    outcome.manifestKey,
                    outcome.shrinkAllowed,
                )
            }
            val refused = (outcome as? SyncOutcome.Stopped)?.reason as? StopReason.Refused
            return if (refused?.reason == SyncDecision.Refused.Reason.SHRUNK) {
                PendingDecision.AllowShrink(refused.published, refused.lastSynced, refused.manifestKey)
            } else {
                null
            }
        }

        private suspend fun startForeground(progress: SyncProgress? = null) {
            try {
                setForeground(
                    ForegroundInfo(
                        NOTIFICATION_ID,
                        notification(progress),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    ),
                )
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                // Android may refuse a foreground start (for example from the background). Carry on without it.
                Log.w(TAG, "foreground start refused: ${e.javaClass.simpleName}")
            }
        }

        private fun notification(progress: SyncProgress?): Notification {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Library sync", NotificationManager.IMPORTANCE_LOW),
            )
            val cancel = WorkManager.getInstance(context).createCancelPendingIntent(id)
            return Notification
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Syncing with the server")
                .setContentText(progress?.let { "${it.done} of ${it.total}" })
                .setOngoing(true)
                .addAction(
                    Notification.Action
                        .Builder(
                            Icon.createWithResource(context, android.R.drawable.ic_menu_close_clear_cancel),
                            "Cancel",
                            cancel,
                        ).build(),
                ).build()
        }

        companion object {
            const val UNIQUE_NAME = "library-sync"
            const val CONFIRMED_MANIFEST = "confirmedManifest"
            const val ALLOW_SHRINK_FOR = "allowShrinkFor"
            private const val CHANNEL_ID = "library-sync"
            private const val NOTIFICATION_ID = 0x5C1
            private const val TAG = "SyncWorker"
        }
    }

/** A cancel the app asked for (the screen or the notification) is not a lost connection (ADR 0134). */
internal fun stoppedReport(
    stopReason: Int,
    last: SyncProgress?,
): SyncReport =
    if (stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP) {
        SyncReport.cancelled(last)
    } else {
        SyncReport.lost(last)
    }
