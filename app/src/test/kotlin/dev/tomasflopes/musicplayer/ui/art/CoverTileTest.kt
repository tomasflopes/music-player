package dev.tomasflopes.musicplayer.ui.art

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CoverTileTest {
    @Test
    fun `initials are the first letters or digits of the first two words`() {
        val expected =
            mapOf(
                "Slow Sunday" to "SS",
                "2 Phones" to "2P",
                "slow sunday mornings" to "SS",
                "Gym" to "G",
                "- (Live) - at home" to "LA",
                "Évora Álbum" to "ÉÁ",
                "E\u0301vora" to "É",
                "..." to "",
                "" to "",
            )

        assertEquals(expected, expected.mapValues { coverTile(it.key).initials })
    }

    @Test
    fun `a name always gets the same tile`() {
        assertEquals(coverTile("Hollow Tide"), coverTile("Hollow " + "Tide"))
    }
}
