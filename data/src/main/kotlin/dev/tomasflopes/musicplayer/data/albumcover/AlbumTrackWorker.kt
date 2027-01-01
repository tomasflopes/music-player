package dev.tomasflopes.musicplayer.data.albumcover

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.FetchResult
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackFetcher

@HiltWorker
class AlbumTrackWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val fetcher: AlbumTrackFetcher,
        private val turn: AlbumLookupTurn,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result =
            when (turn.take { fetcher.run() }) {
                FetchResult.DONE -> Result.success()
                FetchResult.RETRY_LATER -> Result.retry()
            }

        companion object {
            const val UNIQUE_NAME = "album-tracks"
        }
    }
