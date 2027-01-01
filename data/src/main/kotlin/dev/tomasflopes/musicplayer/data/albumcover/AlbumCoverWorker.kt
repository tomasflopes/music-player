package dev.tomasflopes.musicplayer.data.albumcover

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverFetcher
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.FetchResult

@HiltWorker
class AlbumCoverWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val fetcher: AlbumCoverFetcher,
        private val turn: AlbumLookupTurn,
        private val tracks: AlbumTrackRequest,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val result = turn.take { fetcher.run() }
            tracks.request()
            return when (result) {
                FetchResult.DONE -> Result.success()
                FetchResult.RETRY_LATER -> Result.retry()
            }
        }

        companion object {
            const val UNIQUE_NAME = "album-covers"
        }
    }
