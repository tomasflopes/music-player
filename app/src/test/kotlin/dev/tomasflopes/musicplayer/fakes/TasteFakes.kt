package dev.tomasflopes.musicplayer.fakes

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.score.ArtistScore
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.SongScore
import dev.tomasflopes.musicplayer.radio.ShortMessages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class FakeSoundVectorSource(
    var space: SoundSpace,
) : SoundVectorSource {
    override suspend fun space(): SoundSpace = space
}

class FakeShortMessages : ShortMessages {
    val shown = mutableListOf<String>()

    override fun show(text: String) {
        shown += text
    }
}

class FakeMixReader(
    mix: Mix?,
) : MixReader {
    val current = MutableStateFlow(mix)

    override fun observeMixes(): Flow<List<Mix>> = flowOf(listOfNotNull(current.value))

    override fun observeMix(id: MixId): Flow<Mix?> = current

    override suspend fun mix(id: MixId): Mix? = current.value?.takeIf { it.id == id }
}

class FakeStoredMixReader(
    private val stored: Mix,
) : MixReader {
    override fun observeMixes(): Flow<List<Mix>> = flowOf(listOf(stored))

    override fun observeMix(id: MixId): Flow<Mix?> = flowOf(stored.takeIf { it.id == id })

    override suspend fun mix(id: MixId): Mix? = stored.takeIf { it.id == id }
}

class FakePlayEventSource(
    var rows: List<PlayEvent> = emptyList(),
) : PlayEventSource {
    override fun observeSince(sinceEpochMs: Long): Flow<List<PlayEvent>> = flowOf(rows)
}

class FakePlayedSinceSource(
    private val ids: Set<SongId> = emptySet(),
) : PlayedSinceSource {
    val asked = mutableListOf<Long>()

    override fun observePlayedIdsSince(sinceEpochMs: Long): Flow<Set<SongId>> {
        asked += sinceEpochMs
        return flowOf(ids)
    }
}

object EmptyScoreBoard : ScoreBoard {
    override fun observeRanked(): Flow<List<SongScore>> = flowOf(emptyList())

    override fun observeArtistRanked(): Flow<List<ArtistScore>> = flowOf(emptyList())
}
