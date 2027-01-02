package dev.tomasflopes.musicplayer.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicDatabaseMigrationTest {
    private val db = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MusicDatabase::class.java)

    @Test
    fun createsV1AndOpensWithRealBuilder() {
        helper.createDatabase(db, 1).close()

        Room
            .databaseBuilder(ApplicationProvider.getApplicationContext(), MusicDatabase::class.java, db)
            .addMigrations(*Migrations.ALL)
            .build()
            .apply { openHelper.writableDatabase.close() }
            .close()
    }

    @Test
    fun everyGuidelineIndexExists() {
        val database = helper.createDatabase(db, 1)

        fun indexedColumns(table: String): Set<String> {
            val names = mutableListOf<String>()
            database.query("PRAGMA index_list(`$table`)").use { while (it.moveToNext()) names += it.getString(1) }
            return names
                .flatMap { index ->
                    val columns = mutableListOf<String>()
                    database.query("PRAGMA index_info(`$index`)").use { cursor ->
                        while (cursor.moveToNext()) columns += cursor.getString(2)
                    }
                    columns.take(1)
                }.toSet()
        }

        val songIndexes = listOf("artist_id", "album_id", "folder_path", "date_added", "sort_title")
        assertTrue(indexedColumns("song").containsAll(songIndexes))
        assertTrue(indexedColumns("play_event").containsAll(listOf("song_id", "started_at")))
        assertEquals(setOf<String>(), foreignKeys(database, "play_event"))
        database.close()
    }

    @Test
    fun migration1To2KeepsTheLibraryAndAddsTheArtistImageTables() {
        helper.createDatabase(db, 1).use { v1 ->
            v1.execSQL("INSERT INTO artist (id, name, sort_name) VALUES (7, 'Rui Veloso', 'rui veloso')")
        }

        helper.runMigrationsAndValidate(db, 2, true, Migrations.MIGRATION_1_2).use { v2 ->
            v2.query("SELECT name FROM artist WHERE id = 7").use {
                assertTrue(it.moveToFirst())
                assertEquals("Rui Veloso", it.getString(0))
            }
            v2.execSQL(
                "INSERT INTO artist_image_override (artist_id, kind, value, updated_at) " +
                    "VALUES (7, 'generated', NULL, 1)",
            )
            v2.execSQL("INSERT INTO artist_image_lookup (artist_id, picture_url, checked_at) VALUES (7, NULL, 1)")
            v2.query("SELECT COUNT(*) FROM artist_image_override").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
        }
    }

    @Test
    fun migration2To3KeepsTheLibraryAndAddsThePlaylistTables() {
        helper.createDatabase(db, 2).use { v2 ->
            v2.execSQL("INSERT INTO artist (id, name, sort_name) VALUES (7, 'Rui Veloso', 'rui veloso')")
        }

        helper.runMigrationsAndValidate(db, 3, true, Migrations.MIGRATION_2_3).use { v3 ->
            v3.query("SELECT name FROM artist WHERE id = 7").use {
                assertTrue(it.moveToFirst())
                assertEquals("Rui Veloso", it.getString(0))
            }
            v3.execSQL(
                "INSERT INTO playlist (id, name, created_at, updated_at, last_used_at) VALUES (1, 'Gym', 1, 1, 1)",
            )
            v3.execSQL("INSERT INTO playlist_song (playlist_id, song_id, position, added_at) VALUES (1, 42, 0, 1)")
            assertEquals(setOf("playlist"), foreignKeys(v3, "playlist_song"))
        }
    }

    @Test
    fun migration3To4KeepsPlaylistsAndAddsTheAppendOnlyAddLog() {
        helper.createDatabase(db, 3).use { v3 ->
            v3.execSQL(
                "INSERT INTO playlist (id, name, created_at, updated_at, last_used_at) VALUES (1, 'Gym', 1, 1, 1)",
            )
            v3.execSQL("INSERT INTO playlist_song (playlist_id, song_id, position, added_at) VALUES (1, 42, 0, 1)")
        }

        helper.runMigrationsAndValidate(db, 4, true, Migrations.MIGRATION_3_4).use { v4 ->
            v4.query("SELECT COUNT(*) FROM playlist_song").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
            v4.execSQL("INSERT INTO playlist_add_event (song_id, playlist_id, at) VALUES (42, 1, 5)")
            assertEquals(setOf<String>(), foreignKeys(v4, "playlist_add_event"))
        }
    }

    @Test
    fun migration4To5KeepsPlaylistsAndAddsTheDismissedTableThatCascades() {
        helper.createDatabase(db, 4).use { v4 ->
            v4.execSQL(
                "INSERT INTO playlist (id, name, created_at, updated_at, last_used_at) VALUES (1, 'Gym', 1, 1, 1)",
            )
            v4.execSQL("INSERT INTO playlist_song (playlist_id, song_id, position, added_at) VALUES (1, 42, 0, 1)")
            v4.execSQL("INSERT INTO playlist_add_event (song_id, playlist_id, at) VALUES (42, 1, 5)")
        }

        helper.runMigrationsAndValidate(db, 5, true, Migrations.MIGRATION_4_5).use { v5 ->
            v5.query("SELECT COUNT(*) FROM playlist_song").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
            v5.query("SELECT COUNT(*) FROM playlist_add_event").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
            v5.execSQL("PRAGMA foreign_keys = ON")
            v5.execSQL("INSERT INTO playlist_dismissed (playlist_id, song_id, at) VALUES (1, 77, 9)")
            assertEquals(setOf("playlist"), foreignKeys(v5, "playlist_dismissed"))

            v5.execSQL("DELETE FROM playlist WHERE id = 1")
            v5.query("SELECT COUNT(*) FROM playlist_dismissed").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        }
    }

    @Test
    fun migration5To6KeepsTheLibraryAndAddsTheSoundProfileTables() {
        helper.createDatabase(db, 5).use { v5 ->
            v5.execSQL("INSERT INTO artist (id, name, sort_name) VALUES (7, 'Rui Veloso', 'rui veloso')")
        }

        helper.runMigrationsAndValidate(db, 6, true, Migrations.MIGRATION_5_6).use { v6 ->
            v6.query("SELECT name FROM artist WHERE id = 7").use {
                assertTrue(it.moveToFirst())
                assertEquals("Rui Veloso", it.getString(0))
            }
            v6.execSQL(
                "INSERT INTO sound_profile (song_id, profiler_version, features, source, file_size, analysed_at) " +
                    "VALUES (41, 1, X'0000803F', 'mac', 100, 5)",
            )
            v6.execSQL(
                "INSERT INTO analysis_failure (song_id, profiler_version, attempts, last_error) " +
                    "VALUES (41, 1, 2, 'decode failed')",
            )
            v6.query("SELECT length(features), source FROM sound_profile WHERE song_id = 41").use {
                assertTrue(it.moveToFirst())
                assertEquals(4, it.getInt(0))
                assertEquals("mac", it.getString(1))
            }
            assertEquals(setOf<String>(), foreignKeys(v6, "sound_profile"))
            assertEquals(setOf<String>(), foreignKeys(v6, "analysis_failure"))
        }
    }

    @Test
    fun migration6To7KeepsPlaylistsLogAndProfilesAndAddsTheMixTablesThatCascade() {
        helper.createDatabase(db, 6).use { v6 ->
            v6.execSQL(
                "INSERT INTO playlist (id, name, created_at, updated_at, last_used_at) VALUES (1, 'Gym', 1, 1, 1)",
            )
            v6.execSQL("INSERT INTO playlist_song (playlist_id, song_id, position, added_at) VALUES (1, 42, 0, 1)")
            v6.execSQL(
                "INSERT INTO play_event (song_id, started_at, listened_ms, song_duration_ms, ended_by, source, " +
                    "started_by, shuffle, mix_id, playlist_id) " +
                    "VALUES (42, 5, 100, 200, 'completed', 'playlist', 'picked', 0, NULL, 1)",
            )
            v6.execSQL(
                "INSERT INTO sound_profile (song_id, profiler_version, features, source, file_size, analysed_at) " +
                    "VALUES (41, 1, X'0000803F', 'mac', 100, 5)",
            )
        }

        helper.runMigrationsAndValidate(db, 7, true, Migrations.MIGRATION_6_7).use { v7 ->
            listOf("playlist", "playlist_song", "play_event", "sound_profile").forEach { table ->
                v7.query("SELECT COUNT(*) FROM `$table`").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("rows of $table", 1, it.getInt(0))
                }
            }
            v7.execSQL("PRAGMA foreign_keys = ON")
            v7.execSQL("INSERT INTO mix (id, name, created_at, updated_at) VALUES (1, 'Run', 1, 1)")
            v7.execSQL("INSERT INTO mix_seed (mix_id, position, kind, ref_id) VALUES (1, 0, 'song', 42)")
            v7.execSQL("INSERT INTO mix_seed (mix_id, position, kind, ref_id) VALUES (1, 1, 'artist', 7)")
            assertEquals(setOf("mix"), foreignKeys(v7, "mix_seed"))

            v7.execSQL("DELETE FROM mix WHERE id = 1")
            v7.query("SELECT COUNT(*) FROM mix_seed").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        }
    }

    @Test
    fun migration7To8KeepsRowsAndAddsEmptyUsableSyncTables() {
        helper.createDatabase(db, 7).use { v7 ->
            v7.execSQL("INSERT INTO mix (id, name, created_at, updated_at) VALUES (1, 'Run', 1, 1)")
        }

        helper.runMigrationsAndValidate(db, 8, true, Migrations.MIGRATION_7_8).use { v8 ->
            v8.query("SELECT COUNT(*) FROM mix").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
            }
            listOf("synced_file", "phone_only_review").forEach { table ->
                v8.query("SELECT COUNT(*) FROM `$table`").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(0, it.getInt(0))
                }
            }
            v8.execSQL(
                "INSERT INTO synced_file (path, path_key, size, modified_ms, first_seen_ms, synced_at) VALUES ('A/a.mp3', 'a/a.mp3', 1, 2, 3, 4)",
            )
            v8.execSQL("INSERT INTO phone_only_review (path, state, marked_at) VALUES ('A/b.mp3', 'PENDING', 1)")
        }
    }

    @Test
    fun migration8To9KeepsEveryProfileAndLetsTwoVersionsLiveSideBySide() {
        helper.createDatabase(db, 8).use { v8 ->
            v8.execSQL(
                "INSERT INTO sound_profile (song_id, profiler_version, features, source, file_size, analysed_at) " +
                    "VALUES (1, 1, X'0102', 'mac', 100, 5), (2, 1, X'03', 'phone', 200, 6)",
            )
        }

        helper.runMigrationsAndValidate(db, 9, true, Migrations.MIGRATION_8_9).use { v9 ->
            v9.execSQL(
                "INSERT INTO sound_profile (song_id, profiler_version, features, source, file_size, analysed_at) " +
                    "VALUES (1, 2, X'04', 'mac', 100, 7)",
            )
            v9
                .query(
                    "SELECT song_id, profiler_version, hex(features), source, file_size, analysed_at " +
                        "FROM sound_profile ORDER BY song_id, profiler_version",
                ).use { cursor ->
                    val rows =
                        buildList {
                            while (cursor.moveToNext()) add((0..5).joinToString("|") { cursor.getString(it) })
                        }
                    assertEquals(listOf("1|1|0102|mac|100|5", "1|2|04|mac|100|7", "2|1|03|phone|200|6"), rows)
                }
        }
    }

    @Test
    fun migration9To10KeepsTheLogAndAddsTheAlbumCovers() {
        helper.createDatabase(db, 9).use { v9 ->
            v9.execSQL("INSERT INTO album (id, title, album_artist, sort_title) VALUES (3, 'T', 'A', 't')")
            v9.execSQL(
                "INSERT INTO play_event (song_id, started_at, listened_ms, song_duration_ms, ended_by, source, " +
                    "started_by, shuffle) VALUES (1, 1, 1, 1, 'completed', 'songs', 'picked', 0)",
            )
        }

        helper.runMigrationsAndValidate(db, 10, true, Migrations.MIGRATION_9_10).use { v10 ->
            v10.execSQL("PRAGMA foreign_keys = ON")
            v10.execSQL("INSERT INTO album_cover (album_id, kind, file_name, checked_at) VALUES (3, 'HIDDEN', NULL, 1)")
            v10.execSQL("DELETE FROM album WHERE id = 3")
            v10.query("SELECT (SELECT COUNT(*) FROM album_cover), (SELECT COUNT(*) FROM play_event)").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
                assertEquals(1, it.getInt(1))
            }
        }
    }

    @Test
    fun migration10To11KeepsTheSongsAndAddsTheAlbumTracks() {
        helper.createDatabase(db, 10).use { v10 ->
            v10.execSQL("INSERT INTO album (id, title, album_artist, sort_title) VALUES (3, 'T', 'A', 't')")
            v10.execSQL("INSERT INTO album_cover (album_id, kind, file_name, checked_at) VALUES (3, 'HIDDEN', NULL, 1)")
            v10.execSQL(
                "INSERT INTO song (id, media_store_id, volume_name, path, file_name, folder_path, title, sort_title, " +
                    "artist_id, album_id, duration_ms, file_size, file_modified, date_added, has_cover, tag_version, " +
                    "in_library) VALUES (7, 1, 'v', 'p', 'f', '', 'T', 't', 1, 3, 1, 1, 1, 1, 0, 'NONE', 1)",
            )
        }

        helper.runMigrationsAndValidate(db, 11, true, Migrations.MIGRATION_10_11).use { v11 ->
            v11.execSQL("PRAGMA foreign_keys = ON")
            v11.execSQL("INSERT INTO album_track (song_id, album_id, track_number, disc_number) VALUES (7, 3, 1, 1)")
            v11.execSQL("INSERT INTO album_track_lookup (album_id, found, checked_at, signature) VALUES (3, 1, 1, 's')")
            v11.query("SELECT (SELECT COUNT(*) FROM song), (SELECT COUNT(*) FROM album_cover)").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
                assertEquals(1, it.getInt(1))
            }
            v11.execSQL("DELETE FROM song WHERE id = 7")
            v11.execSQL("DELETE FROM album WHERE id = 3")
            v11.query("SELECT (SELECT COUNT(*) FROM album_track), (SELECT COUNT(*) FROM album_track_lookup)").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
                assertEquals(0, it.getInt(1))
            }
        }
    }

    @Test
    fun migration11To12KeepsTheSongsAndAddsTheStyles() {
        helper.createDatabase(db, 11).use { v11 ->
            v11.execSQL(
                "INSERT INTO song (id, media_store_id, volume_name, path, file_name, folder_path, title, sort_title, " +
                    "artist_id, album_id, duration_ms, file_size, file_modified, date_added, has_cover, tag_version, " +
                    "in_library) VALUES (7, 1, 'v', 'p', 'f', '', 'T', 't', 1, 3, 1, 1, 1, 1, 0, 'NONE', 1)",
            )
        }

        helper.runMigrationsAndValidate(db, 12, true, Migrations.MIGRATION_11_12).use { v12 ->
            v12.execSQL("PRAGMA foreign_keys = ON")
            v12.execSQL("INSERT INTO style (id, name) VALUES (11, 'Made up')")
            v12.execSQL("INSERT INTO song_style (song_id, style_id, margin) VALUES (7, 11, 0.25)")
            v12.query("SELECT (SELECT COUNT(*) FROM song), (SELECT COUNT(*) FROM song_style)").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
                assertEquals(1, it.getInt(1))
            }
            v12.execSQL("DELETE FROM song WHERE id = 7")
            v12.query("SELECT COUNT(*) FROM song_style").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        }
    }

    @Test
    fun migration12To13KeepsTheLookupsAndAddsTheMissingTracks() {
        helper.createDatabase(db, 12).use { v12 ->
            v12.execSQL("INSERT INTO album (id, title, sort_title, album_artist) VALUES (3, 'A', 'a', 'B')")
            v12.execSQL("INSERT INTO album_track_lookup (album_id, found, checked_at, signature) VALUES (3, 1, 1, 's')")
        }

        helper.runMigrationsAndValidate(db, 13, true, Migrations.MIGRATION_12_13).use { v13 ->
            v13.execSQL("PRAGMA foreign_keys = ON")
            v13.query("SELECT found, tracks_known FROM album_track_lookup").use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
                assertEquals(0, it.getInt(1))
            }
            v13.execSQL(
                "INSERT INTO album_missing_track (album_id, track_id, title, artist, track_number, disc_number, " +
                    "duration_sec, hidden) VALUES (3, 9, 'T', 'B', 2, 1, 100, 0)",
            )
            v13.execSQL("DELETE FROM album WHERE id = 3")
            v13.query("SELECT COUNT(*) FROM album_missing_track").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        }
    }

    private fun foreignKeys(
        database: androidx.sqlite.db.SupportSQLiteDatabase,
        table: String,
    ): Set<String> {
        val tables = mutableSetOf<String>()
        database.query("PRAGMA foreign_key_list(`$table`)").use { while (it.moveToNext()) tables += it.getString(2) }
        return tables
    }
}
