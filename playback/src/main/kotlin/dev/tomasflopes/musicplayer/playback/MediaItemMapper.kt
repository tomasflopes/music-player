package dev.tomasflopes.musicplayer.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.playback.queue.QueueEntry

data class ItemFields(
    val mediaId: String,
    val uri: String,
    val title: String,
    val artist: String,
    val albumTitle: String?,
    val artworkUri: String?,
)

open class MediaItemMapper {
    @Suppress("UnusedParameter") // callers pass the entry, no field comes from it
    fun fieldsOf(
        entry: QueueEntry,
        song: Song,
    ) = ItemFields(
        mediaId = song.id.value.toString(),
        uri = song.contentUri,
        title = song.title,
        artist = song.artistName,
        albumTitle = song.albumTitle,
        artworkUri = artworkUriOf(song),
    )

    open fun toMediaItem(
        entry: QueueEntry,
        song: Song,
    ): MediaItem {
        val fields = fieldsOf(entry, song)
        val metadata =
            MediaMetadata
                .Builder()
                .setTitle(fields.title)
                .setArtist(fields.artist)
                .setAlbumTitle(fields.albumTitle)
                .setArtworkUri(fields.artworkUri?.let(Uri::parse))
                .build()
        return MediaItem
            .Builder()
            .setMediaId(fields.mediaId)
            .setUri(fields.uri)
            .setMediaMetadata(metadata)
            .build()
    }

    open fun withCoverOf(
        item: MediaItem,
        song: Song,
    ): MediaItem {
        val artwork = artworkUriOf(song)?.let(Uri::parse)
        return item
            .buildUpon()
            .setMediaMetadata(
                item.mediaMetadata
                    .buildUpon()
                    .setArtworkUri(artwork)
                    .build(),
            ).build()
    }

    private fun artworkUriOf(song: Song): String? =
        if (song.hasCover) CoverUri.of(song.id, song.keptCover?.substringAfterLast('/')) else null

    fun songIdOf(mediaId: String): SongId? = mediaId.toLongOrNull()?.let(::SongId)
}
