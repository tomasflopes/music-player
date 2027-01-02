package dev.tomasflopes.musicplayer.shortcut

import android.content.Intent
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ShortcutIntentsTest {
    @Test
    fun `the three actions are understood`() {
        assertEquals(PlayCommand.StartMix(MixId(7)), ShortcutIntents.parse(ShortcutIntents.ACTION_MIX, 7))
        assertEquals(PlayCommand.StartDiscover, ShortcutIntents.parse(ShortcutIntents.ACTION_DISCOVER, 0))
        assertEquals(PlayCommand.ShuffleAll, ShortcutIntents.parse(ShortcutIntents.ACTION_SHUFFLE_ALL, 0))
    }

    @Test
    fun `the share screen can open Library sync without starting a sync`() {
        assertEquals(
            OpenLibrarySync(sync = false),
            ShortcutIntents.parse(ShortcutIntents.ACTION_OPEN_LIBRARY_SYNC, 0),
        )
    }

    @Test
    fun `Sync now is only taken from the app's own shortcut`() {
        assertEquals(
            OpenLibrarySync(sync = true),
            ShortcutIntents.parse(ShortcutIntents.ACTION_SYNC_NOW, 0, fromSyncAlias = true),
        )
        assertNull(ShortcutIntents.parse(ShortcutIntents.ACTION_SYNC_NOW, 0))
    }

    @Test
    fun `turning the screen does not sync again`() {
        assertNull(
            ShortcutIntents.toRun(ShortcutIntents.ACTION_SYNC_NOW, 0, 0, restored = true, fromSyncAlias = true),
        )
    }

    @Test
    fun `anything else is ignored`() {
        assertNull(ShortcutIntents.parse(null, 7))
        assertNull(ShortcutIntents.parse("android.intent.action.MAIN", 7))
        assertNull(ShortcutIntents.parse("dev.tomasflopes.musicplayer.action.DELETE_MIX", 7))
        assertNull(ShortcutIntents.parse(ShortcutIntents.ACTION_MIX, 0))
        assertNull(ShortcutIntents.parse(ShortcutIntents.ACTION_MIX, -3))
    }

    @Test
    fun `each new intent runs, also the same one twice`() {
        val first = ShortcutIntents.toRun(ShortcutIntents.ACTION_SHUFFLE_ALL, 0, 0, restored = false)
        val second = ShortcutIntents.toRun(ShortcutIntents.ACTION_SHUFFLE_ALL, 0, 0, restored = false)

        assertEquals(PlayCommand.ShuffleAll, first)
        assertEquals(PlayCommand.ShuffleAll, second)
    }

    @Test
    fun `a rebuilt activity does not run its intent again`() {
        assertNull(ShortcutIntents.toRun(ShortcutIntents.ACTION_SHUFFLE_ALL, 0, 0, restored = true))
    }

    @Test
    fun `reopening from the recent apps does not run it again`() {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY

        assertNull(ShortcutIntents.toRun(ShortcutIntents.ACTION_SHUFFLE_ALL, 0, flags, restored = false))
    }
}
