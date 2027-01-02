package dev.tomasflopes.musicplayer.data.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.sync.ConfirmReason
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.PartialEntry
import dev.tomasflopes.musicplayer.core.sync.PartialJournalContract
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.PlanSummary
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

private const val SECRET = "tok-made-up-1234567890"

@RunWith(AndroidJUnit4::class)
class SyncStoresTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var file: File
    private lateinit var store: DataStore<Preferences>
    private val alias = "library-sync-token-test-${UUID.randomUUID()}"

    @Before
    fun open() {
        file = File(context.cacheDir, "sync-test-${UUID.randomUUID()}.preferences_pb")
        store = PreferenceDataStoreFactory.create(scope = scope) { file }
    }

    @After
    fun close() {
        scope.cancel()
        file.delete()
        java.security.KeyStore
            .getInstance("AndroidKeyStore")
            .apply { load(null) }
            .deleteEntry(alias)
    }

    @Test
    fun tokenSaveReadClearAndHasTokenFollows() =
        runBlocking {
            val tokens = KeystoreSyncTokenStore(store, alias)
            assertFalse(tokens.hasToken.first())
            assertNull(tokens.read())
            tokens.save("  $SECRET \n")
            assertTrue(tokens.hasToken.first())
            assertEquals(SECRET, tokens.read())
            tokens.clear()
            assertFalse(tokens.hasToken.first())
            assertNull(tokens.read())
        }

    @Test
    fun theStoredBytesDoNotContainTheToken() =
        runBlocking {
            KeystoreSyncTokenStore(store, alias).save(SECRET)
            val bytes = file.readBytes()
            assertTrue(bytes.isNotEmpty())
            assertFalse(String(bytes, Charsets.ISO_8859_1).contains(SECRET))
        }

    @Test
    fun corruptDataReadsAsNull() =
        runBlocking {
            val tokens = KeystoreSyncTokenStore(store, alias)
            tokens.save(SECRET)
            store.edit { it[TOKEN_CIPHERTEXT] = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" }
            assertNull(tokens.read())
            store.edit { it[TOKEN_IV] = "not base64 !!" }
            assertNull(tokens.read())
        }

    @Test
    fun settingsDefaultToOffNoAddressWifiOnly() =
        runBlocking {
            val settings = DataStoreSyncSettingsStore(store)
            assertEquals(SyncSettings(enabled = false, baseUrl = null, wifiOnly = true), settings.settings.first())
            settings.setEnabled(true)
            settings.setBaseUrl(" https://server ")
            settings.setWifiOnly(false)
            assertEquals(SyncSettings(true, "https://server", false), settings.settings.first())
            settings.setBaseUrl(null)
            assertNull(settings.settings.first().baseUrl)
            settings.setAddMusicPage("https://page")
            assertEquals("https://page", settings.settings.first().addMusicPage)
            settings.setAddMusicPage(null)
            assertNull(settings.settings.first().addMusicPage)
        }

    @Test
    fun statusRoundTripsThroughTheStore() =
        runBlocking {
            val status = DataStoreSyncStatusStore(store)
            assertNull(status.last.first())
            val run = LastRun(99, SyncReport(ReportKind.NEEDS_CONFIRMATION, toDownload = 5))
            val pending =
                PendingDecision.Confirm(
                    PlanSummary(1, 5, 0, 2, 0, 1000),
                    setOf(ConfirmReason.FIRST_SYNC),
                    "k",
                )
            status.save(run, pending)
            assertEquals(run, status.last.first())
            assertEquals(pending, status.pending.first())
            status.save(run, null)
            assertNull(status.pending.first())
        }

    @Test
    fun metaStoreKeepsTheEtag() =
        runBlocking {
            val meta = DataStoreSyncMetaStore(store)
            assertNull(meta.profilesEtag())
            meta.setStylesEtag("\"y1\"")
            assertEquals("\"y1\"", meta.stylesEtag())
            meta.setStylesEtag(null)
            assertNull(meta.stylesEtag())
            meta.setProfilesEtag("\"e1\"")
            assertEquals("\"e1\"", meta.profilesEtag())
            meta.setProfilesEtag(null)
            assertNull(meta.profilesEtag())
        }

    @Test
    fun metaStoreKeepsTheSyncedRoot() =
        runBlocking {
            val meta = DataStoreSyncMetaStore(store)
            assertNull(meta.syncedRoot())
            meta.setSyncedRoot("content://tree/a")
            assertEquals("content://tree/a", meta.syncedRoot())
        }

    @Test
    fun partialJournalKeepsTheContract() = runBlocking { PartialJournalContract.check(DataStorePartialJournal(store)) }

    @Test
    fun partialJournalDropsAnUnreadableEntry() =
        runBlocking {
            store.edit { it[PARTIALS] = setOf("not json", """{"root":"a/"}""") }
            val journal = DataStorePartialJournal(store)
            assertEquals(emptyList<PartialEntry>(), journal.all("a/"))
            journal.add("a/", "x.mp3", 1)
            assertEquals(listOf(PartialEntry("x.mp3", 1)), journal.all("a/"))
        }
}
