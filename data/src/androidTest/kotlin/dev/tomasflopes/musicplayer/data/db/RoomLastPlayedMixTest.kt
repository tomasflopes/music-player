package dev.tomasflopes.musicplayer.data.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.log.LastPlayedMixContract
import dev.tomasflopes.musicplayer.data.repo.RoomPlayHistory
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** The Room log meets the last-played contract. Runs under `deviceCheck`. */
@RunWith(AndroidJUnit4::class)
class RoomLastPlayedMixTest {
    @Test
    fun roomMeetsTheLastPlayedMixContract() =
        LastPlayedMixContract.check { rows ->
            RoomPlayHistory(inMemoryDatabase()).also { history ->
                runBlocking { rows.forEach { history.append(it) } }
            }
        }
}
