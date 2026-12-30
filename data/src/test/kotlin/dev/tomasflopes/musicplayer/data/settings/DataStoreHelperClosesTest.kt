package dev.tomasflopes.musicplayer.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.tomasflopes.musicplayer.core.taste.helper.HelperCloses
import dev.tomasflopes.musicplayer.core.taste.helper.HelperClosesContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DataStoreHelperClosesTest {
    @TempDir
    lateinit var folder: File

    private val scope = CoroutineScope(Dispatchers.IO + Job())

    @AfterEach
    fun close() = scope.cancel()

    @Test
    fun `meets the contract`() = HelperClosesContract.check(closes())

    private fun closes(): HelperCloses =
        DataStoreHelperCloses(PreferenceDataStoreFactory.create(scope = scope) { File(folder, "t.preferences_pb") })
}
