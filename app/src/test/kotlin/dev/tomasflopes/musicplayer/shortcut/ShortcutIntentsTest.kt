package dev.tomasflopes.musicplayer.shortcut

import android.content.Intent
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ShortcutIntentsTest {
    @Test
    fun `the three actions are understood`() {
        assertEquals(ShortcutCommand.StartMix(MixId(7)), ShortcutIntents.parse(ShortcutIntents.ACTION_MIX, 7))
        assertEquals(ShortcutCommand.StartDiscover, ShortcutIntents.parse(ShortcutIntents.ACTION_DISCOVER, 0))
        assertEquals(ShortcutCommand.ShuffleAll, ShortcutIntents.parse(ShortcutIntents.ACTION_SHUFFLE_ALL, 0))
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

        assertEquals(ShortcutCommand.ShuffleAll, first)
        assertEquals(ShortcutCommand.ShuffleAll, second)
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
