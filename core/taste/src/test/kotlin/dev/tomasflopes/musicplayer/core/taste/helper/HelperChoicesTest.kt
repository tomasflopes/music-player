package dev.tomasflopes.musicplayer.core.taste.helper

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HelperChoicesTest {
    private val choices = HelperChoices()
    private val discover = HelperList("discover", "Discover", PlaySource.DISCOVER, hasSongs = true)
    private val rewind = HelperList("rewind", "Rewind", PlaySource.REWIND, hasSongs = true)

    private fun mix(id: Long) = Mix(MixId(id), "Mix $id", emptyList(), 0, 0)

    private fun context(
        source: PlaySource? = PlaySource.SONGS,
        mixId: Long? = null,
        mixes: List<Mix> = emptyList(),
        recent: List<Long> = emptyList(),
        lists: List<HelperList> = listOf(discover, rewind),
        empty: Boolean = false,
    ) = HelperContext(source, mixId, mixes, recent, lists, empty)

    private fun labels(context: HelperContext) =
        choices.pick(context).map {
            when (it) {
                is HelperChoice.OfMix -> it.name
                is HelperChoice.OfList -> it.title
                HelperChoice.ShuffleAll -> "Shuffle all"
            }
        }

    @Test
    fun `other mixes come first, the one played last first, three at most`() {
        val mixes = listOf(mix(1), mix(2), mix(3), mix(4))

        assertEquals(listOf("Mix 3", "Mix 1", "Mix 2"), labels(context(mixes = mixes, recent = listOf(3, 1))))
    }

    @Test
    fun `the playing mix is left out and the fallbacks fill up`() {
        val playing = context(source = PlaySource.MIX, mixId = 1, mixes = listOf(mix(1)), recent = listOf(1))

        assertEquals(listOf("Discover", "Rewind", "Shuffle all"), labels(playing))
    }

    @Test
    fun `with no mixes the lists and Shuffle all are offered`() {
        assertEquals(listOf("Discover", "Rewind", "Shuffle all"), labels(context()))
    }

    @Test
    fun `what is playing is never offered`() {
        assertEquals(listOf("Rewind", "Shuffle all"), labels(context(source = PlaySource.DISCOVER)))
        assertEquals(listOf("Discover", "Shuffle all"), labels(context(source = PlaySource.REWIND)))
        assertEquals(listOf("Discover", "Rewind"), labels(context(source = PlaySource.SHUFFLE_ALL)))
    }

    @Test
    fun `an empty list is not offered`() {
        val lists = listOf(discover, rewind.copy(hasSongs = false))

        assertEquals(listOf("Discover", "Shuffle all"), labels(context(lists = lists)))
    }

    @Test
    fun `an empty library has nothing to offer`() {
        assertEquals(emptyList<String>(), labels(context(mixes = listOf(mix(1)), empty = true)))
    }
}
