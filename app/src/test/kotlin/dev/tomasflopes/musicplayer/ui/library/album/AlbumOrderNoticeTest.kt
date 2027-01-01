package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumSong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.trackSignature
import dev.tomasflopes.musicplayer.fakes.testSong
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AlbumOrderNoticeTest {
    private val unnumbered = listOf(testSong(1), testSong(2))
    private val numbered = listOf(testSong(1, trackNumber = 1), testSong(2, trackNumber = 2))
    private val signature = trackSignature(unnumbered.map { AlbumSong(it.id, it.title, it.durationMs) })
    private val refused = TrackLookup(found = false, checkedAtMs = 0, signature = signature)

    @Test
    fun `every song numbered is in album order`() =
        assertEquals(AlbumOrderNotice.InOrder, albumOrderNotice(numbered, refused, online = false))

    @Test
    fun `some songs numbered counts them`() =
        assertEquals(
            AlbumOrderNotice.Partial(1, 2),
            albumOrderNotice(listOf(numbered[0], unnumbered[1]), null, online = true),
        )

    @Test
    fun `looked up and nothing accepted is not found, whatever the setting`() {
        assertEquals(AlbumOrderNotice.NotFound, albumOrderNotice(unnumbered, refused, online = true))
        assertEquals(AlbumOrderNotice.NotFound, albumOrderNotice(unnumbered, refused, online = false))
    }

    @Test
    fun `not looked up with the setting on is not checked yet`() =
        assertEquals(AlbumOrderNotice.NotChecked, albumOrderNotice(unnumbered, null, online = true))

    @Test
    fun `no numbers with the setting off is sorted by file name`() =
        assertEquals(AlbumOrderNotice.ByFileName, albumOrderNotice(unnumbered, null, online = false))

    @Test
    fun `a lookup whose signature no longer fits counts as not looked up`() {
        val stale = refused.copy(signature = "other")

        assertEquals(AlbumOrderNotice.NotChecked, albumOrderNotice(unnumbered, stale, online = true))
        assertEquals(AlbumOrderNotice.ByFileName, albumOrderNotice(unnumbered, stale, online = false))
    }

    @Test
    fun `one song says nothing`() = assertNull(albumOrderNotice(numbered.take(1), null, online = true))
}
