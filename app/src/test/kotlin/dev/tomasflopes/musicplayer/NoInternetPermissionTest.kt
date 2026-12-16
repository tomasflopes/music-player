package dev.tomasflopes.musicplayer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** The app is offline except for artist photos (ADR 0028): the merged manifest asks for exactly these permissions. */
class NoInternetPermissionTest {
    private fun manifest(property: String) = File(checkNotNull(System.getProperty(property))).readText()

    private fun permissions(manifest: String) =
        Regex("<uses-permission[^>]*android:name=\"([^\"]+)\"")
            .findAll(manifest)
            .map { it.groupValues[1] }
            .filter { it.startsWith("android.permission.") }
            .toSortedSet()

    private fun assertOnly(
        property: String,
        alsoAllowed: Set<String>,
    ) {
        val permissions = permissions(manifest(property))
        val extras = permissions.filterNot { it in EXPECTED || it in PLATFORM_ADDED || it in alsoAllowed }
        assertEquals(emptyList<String>(), extras, "Unexpected permissions in the merged manifest")
        assertTrue(permissions.containsAll(EXPECTED), "Missing permissions: ${EXPECTED - permissions}")
    }

    @Test
    fun `merged manifest asks only for audio, internet and network state`() =
        assertOnly("musicplayer.mergedManifest", WRITE_SPIKE)

    @Test
    fun `release manifest asks only for audio, internet and network state`() =
        assertOnly("musicplayer.releaseManifest", emptySet())

    @Test
    fun `merged manifests are the real ones`() {
        assertTrue(manifest("musicplayer.mergedManifest").contains("dev.tomasflopes.musicplayer"))
        assertTrue(manifest("musicplayer.releaseManifest").contains("dev.tomasflopes.musicplayer"))
    }

    private companion object {
        val EXPECTED =
            sortedSetOf(
                "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.INTERNET",
                "android.permission.READ_MEDIA_AUDIO",
            )

        /** Debug builds only, for the write spike (`debug/writespike`). Remove this together with the spike. */
        val WRITE_SPIKE =
            setOf(
                "android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.MANAGE_MEDIA",
                "android.permission.ACCESS_MEDIA_LOCATION",
            )

        /** Added by libraries for their own use, never by this app's code (WorkManager, Media3 foreground service). */
        val PLATFORM_ADDED =
            setOf(
                "android.permission.WAKE_LOCK",
                "android.permission.FOREGROUND_SERVICE",
                "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
                "android.permission.RECEIVE_BOOT_COMPLETED",
                "android.permission.POST_NOTIFICATIONS",
            )
    }
}
