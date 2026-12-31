package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.navigation.LocalOpenPage
import dev.tomasflopes.musicplayer.ui.navigation.SongPage
import dev.tomasflopes.musicplayer.ui.navigation.titlePage
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private const val TITLE_LINES = 2
private val LineTouchHeight = 48.dp
private val LineTopPadding = 2.dp

internal fun artistWidth(
    artist: Int,
    album: Int,
    room: Int,
): Int = minOf(artist, maxOf(room / 2, room - album))

@Composable
internal fun SongText(
    song: Song,
    modifier: Modifier = Modifier,
) {
    val open = LocalOpenPage.current
    val titlePage = song.titlePage()
    Column(modifier.padding(end = Spacing.xs)) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = titlePage.clickLabel(), role = Role.Button) { open(titlePage) },
        )
        val albumTitle = song.albumTitle?.takeIf { it.isNotBlank() }
        val albumId = song.albumId
        if (albumId == null || albumTitle == null) {
            LinePart(song.artistName, SongPage.Artist(song.artistId), open)
        } else {
            ArtistAndAlbum {
                LinePart(song.artistName, SongPage.Artist(song.artistId), open)
                LineText(" · ", Modifier.padding(top = LineTopPadding))
                LinePart(albumTitle, SongPage.Album(albumId), open)
            }
        }
    }
}

private fun SongPage.clickLabel() =
    when (this) {
        is SongPage.Album -> "Open album"
        is SongPage.Artist -> "Open artist"
    }

@Composable
private fun LinePart(
    text: String,
    page: SongPage,
    open: (SongPage) -> Unit,
) {
    Box(
        Modifier
            .height(LineTouchHeight)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = page.clickLabel(), role = Role.Button) { open(page) },
    ) {
        LineText(text, Modifier.padding(top = LineTopPadding))
    }
}

@Composable
private fun LineText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun ArtistAndAlbum(content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val (artist, separator, album) = measurables
        val loose = Constraints()
        val dot = separator.measure(loose)
        val room = (constraints.maxWidth - dot.width).coerceAtLeast(0)
        val artistWanted = artist.maxIntrinsicWidth(constraints.maxHeight)
        val albumWanted = album.maxIntrinsicWidth(constraints.maxHeight)
        val left = artist.measure(Constraints(maxWidth = artistWidth(artistWanted, albumWanted, room)))
        val right = album.measure(Constraints(maxWidth = (room - left.width).coerceAtLeast(0)))
        val height = maxOf(left.height, right.height)
        layout(constraints.maxWidth, height) {
            left.placeRelative(0, 0)
            dot.placeRelative(left.width, 0)
            right.placeRelative(left.width + dot.width, 0)
        }
    }
}
