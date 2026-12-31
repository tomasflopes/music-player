package dev.tomasflopes.musicplayer.ui.settings.review

import dev.tomasflopes.musicplayer.core.sync.DeleteBlock
import dev.tomasflopes.musicplayer.core.sync.DeleteResult
import dev.tomasflopes.musicplayer.core.sync.ReviewItem
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.fakes.testSong
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReviewUiStateTest {
    private val song = testSong(1, title = "Twice").copy(path = "Music/a/1.mp3")
    private val items = listOf(ReviewItem("a/1.mp3", false, 1), ReviewItem("b/2.mp3", false, 1))

    private fun ui(
        rows: List<ReviewItem> = items,
        running: Boolean = false,
        access: WriteAccess? = WriteAccess.Ready,
        deleting: Boolean = false,
    ) = reviewUi(rows, listOf(song), "Music/", running, access, deleting)

    @Test
    fun `a listed song has its title, an unlisted file its name`() {
        assertEquals(
            listOf(ReviewRow("a/1.mp3", "Twice", song), ReviewRow("b/2.mp3", "2.mp3", null)),
            ui().pending,
        )
    }

    @Test
    fun `the row value counts what is to review and what is kept`() {
        val kept = ReviewItem("k.mp3", true, 1)
        assertNull(ui(emptyList()).rowValue)
        assertEquals("2 to review", ui().rowValue)
        assertEquals("2 to review, 1 kept", ui(items + kept).rowValue)
        assertEquals("1 kept", ui(listOf(kept)).rowValue)
    }

    @Test
    fun `a sync or a delete turns everything off, no write access only delete`() {
        assertTrue(ui().canAct && ui().canDelete)
        ui(running = true).let {
            assertFalse(it.canAct || it.canDelete)
            assertEquals("Wait for the sync to finish.", it.reason)
        }
        ui(deleting = true).let {
            assertFalse(it.canAct || it.canDelete)
            assertTrue(it.deleting)
        }
        ui(access = WriteAccess.NeedsWriteGrant("t")).let {
            assertTrue(it.canAct)
            assertFalse(it.canDelete)
            assertEquals("Allow the app to write to your music folder in Library sync.", it.reason)
        }
        assertFalse(ui(access = null).canDelete)
    }

    @Test
    fun `dialogs say how many`() {
        val one = deleteDialog(ui().pending.take(1))
        assertEquals("Delete \"Twice\" from this phone?", one.title)
        assertEquals(
            "It isn't on the server, so this may be the only copy. This can't be undone. Its plays stay in your stats.",
            one.text,
        )
        val two = deleteDialog(ui().pending)
        assertEquals("Delete 2 songs from this phone?", two.title)
        assertEquals(
            "They aren't on the server, so these may be the only copies. This can't be undone. " +
                "Their plays stay in your stats.",
            two.text,
        )
        assertEquals("Keep all 12 songs? You can undo this below.", keepAllDialog(12).text)
        assertEquals("Keep 1 song? You can undo this below.", keepAllDialog(1).text)
    }

    @Test
    fun `what happened is said in the right number`() {
        assertEquals("Deleted 3 songs.", deletedNotice(DeleteResult(deleted = 3)))
        assertEquals("Deleted 1 song.", deletedNotice(DeleteResult(deleted = 1)))
        assertEquals("Deleted 2 songs. 1 couldn't be deleted.", deletedNotice(DeleteResult(deleted = 2, failed = 1)))
        assertEquals("1 is on the server now, so it was kept.", deletedNotice(DeleteResult(onServer = 1)))
        assertEquals(
            "Deleted 1 song. 2 are on the server now, so they were kept.",
            deletedNotice(DeleteResult(deleted = 1, onServer = 2)),
        )
        assertNull(deletedNotice(DeleteResult(skipped = 1)))
        assertEquals("Wait for the sync to finish.", deletedNotice(DeleteResult(blocked = DeleteBlock.SYNC_RUNNING)))
    }
}
