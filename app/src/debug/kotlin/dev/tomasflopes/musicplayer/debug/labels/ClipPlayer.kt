package dev.tomasflopes.musicplayer.debug.labels

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Plays one clip at a time, apart from the app's player and from any media session. */
interface ClipPlayer {
    fun play(
        uri: String,
        startMs: Long,
        onError: () -> Unit,
    )

    /** Stops and gives up audio focus; the next [play] starts afresh. */
    fun release()
}

/**
 * An ExoPlayer of its own with audio focus, as the Transition lab's (ADR 0093): the app's player pauses by focus and
 * keeps its queue and position. No session, so nothing is logged, queued or shown as playing media.
 */
@OptIn(UnstableApi::class)
class ExoClipPlayer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ClipPlayer {
        private var player: ExoPlayer? = null
        private var listener: Player.Listener? = null

        override fun play(
            uri: String,
            startMs: Long,
            onError: () -> Unit,
        ) {
            val current = player ?: create().also { player = it }
            listener?.let(current::removeListener)
            listener =
                object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) = onError()
                }.also(current::addListener)
            val clip =
                MediaItem.ClippingConfiguration
                    .Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(startMs + LabelConfig.CLIP_MS)
                    .build()
            current.setMediaItem(
                MediaItem
                    .Builder()
                    .setUri(uri)
                    .setClippingConfiguration(clip)
                    .build(),
            )
            current.prepare()
            current.play()
        }

        override fun release() {
            player?.release()
            player = null
            listener = null
        }

        private fun create(): ExoPlayer {
            // A clip starts inside the song, so an MP3 without a seek table must still be seekable.
            val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
            return ExoPlayer
                .Builder(context, DefaultMediaSourceFactory(context, extractors))
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true,
                ).setHandleAudioBecomingNoisy(true)
                .build()
        }
    }
