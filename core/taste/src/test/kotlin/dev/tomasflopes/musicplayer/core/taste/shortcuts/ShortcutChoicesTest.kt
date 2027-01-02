package dev.tomasflopes.musicplayer.core.taste.shortcuts

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ShortcutChoicesTest {
    private val choices = ShortcutChoices()
    private val discover = HelperList("discover", "Discover", PlaySource.DISCOVER, hasSongs = true)

    private fun mix(id: Long) = Mix(MixId(id), "Mix $id", emptyList(), 0, 0)

    private fun of(id: Long) = HelperChoice.OfMix(MixId(id), "Mix $id")

    @Test
    fun `the three mixes played last, then Shuffle all`() {
        val picked = choices.pick((1L..5L).map(::mix), listOf(4, 2, 5, 1), discover, libraryIsEmpty = false)

        assertEquals(listOf(of(4), of(2), of(5), HelperChoice.ShuffleAll), picked)
    }

    @Test
    fun `mixes never played keep their order after the played ones`() {
        val picked = choices.pick((1L..3L).map(::mix), listOf(3, 99), null, libraryIsEmpty = false)

        assertEquals(listOf(of(3), of(1), of(2), HelperChoice.ShuffleAll), picked)
    }

    @Test
    fun `Discover takes a free place once`() {
        val picked = choices.pick(listOf(mix(1)), emptyList(), discover, libraryIsEmpty = false)

        assertEquals(
            listOf(of(1), HelperChoice.OfList("discover", "Discover"), HelperChoice.ShuffleAll),
            picked,
        )
    }

    @Test
    fun `an empty Discover is not offered`() {
        val picked = choices.pick(emptyList(), emptyList(), discover.copy(hasSongs = false), libraryIsEmpty = false)

        assertEquals(listOf(HelperChoice.ShuffleAll), picked)
    }

    @Test
    fun `a taken place means one mix fewer and Discover still fills`() {
        val three = choices.pick((1L..3L).map(::mix), emptyList(), null, libraryIsEmpty = false, taken = 1)
        val one = choices.pick(listOf(mix(1)), emptyList(), discover, libraryIsEmpty = false, taken = 1)

        assertEquals(listOf(of(1), of(2), HelperChoice.ShuffleAll), three)
        assertEquals(listOf(of(1), HelperChoice.OfList("discover", "Discover"), HelperChoice.ShuffleAll), one)
    }

    @Test
    fun `an empty library offers nothing`() {
        assertEquals(emptyList<HelperChoice>(), choices.pick(listOf(mix(1)), emptyList(), discover, true))
    }
}
