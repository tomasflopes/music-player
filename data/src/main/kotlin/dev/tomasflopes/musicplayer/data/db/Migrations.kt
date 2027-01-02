package dev.tomasflopes.musicplayer.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Never destructive: the listening log must survive every upgrade.
object Migrations {
    val MIGRATION_1_2: Migration =
        object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `artist_image_override` (`artist_id` INTEGER NOT NULL, " +
                        "`kind` TEXT NOT NULL, `value` TEXT, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`artist_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `artist_image_lookup` (`artist_id` INTEGER NOT NULL, " +
                        "`picture_url` TEXT, `checked_at` INTEGER NOT NULL, PRIMARY KEY(`artist_id`))",
                )
            }
        }

    val MIGRATION_2_3: Migration =
        object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, " +
                        "`last_used_at` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_last_used_at` ON `playlist` (`last_used_at`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_song` (`playlist_id` INTEGER NOT NULL, " +
                        "`song_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, `added_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlist_id`, `song_id`), " +
                        "FOREIGN KEY(`playlist_id`) REFERENCES `playlist`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_song_song_id` ON `playlist_song` (`song_id`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_song_playlist_id_position` " +
                        "ON `playlist_song` (`playlist_id`, `position`)",
                )
            }
        }

    val MIGRATION_3_4: Migration =
        object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_add_event` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`song_id` INTEGER NOT NULL, `playlist_id` INTEGER NOT NULL, `at` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_add_event_at` ON `playlist_add_event` (`at`)",
                )
            }
        }

    val MIGRATION_4_5: Migration =
        object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_dismissed` (`playlist_id` INTEGER NOT NULL, " +
                        "`song_id` INTEGER NOT NULL, `at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlist_id`, `song_id`), " +
                        "FOREIGN KEY(`playlist_id`) REFERENCES `playlist`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

    val MIGRATION_5_6: Migration =
        object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sound_profile` (`song_id` INTEGER NOT NULL, " +
                        "`profiler_version` INTEGER NOT NULL, `features` BLOB NOT NULL, `source` TEXT NOT NULL, " +
                        "`file_size` INTEGER NOT NULL, `analysed_at` INTEGER NOT NULL, PRIMARY KEY(`song_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `analysis_failure` (`song_id` INTEGER NOT NULL, " +
                        "`profiler_version` INTEGER NOT NULL, `attempts` INTEGER NOT NULL, " +
                        "`last_error` TEXT NOT NULL, PRIMARY KEY(`song_id`, `profiler_version`))",
                )
            }
        }

    val MIGRATION_6_7: Migration =
        object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mix` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mix_seed` (`mix_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                        "`kind` TEXT NOT NULL, `ref_id` INTEGER NOT NULL, PRIMARY KEY(`mix_id`, `kind`, `ref_id`), " +
                        "FOREIGN KEY(`mix_id`) REFERENCES `mix`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mix_seed_mix_id_position` ON `mix_seed` (`mix_id`, `position`)",
                )
            }
        }

    val MIGRATION_7_8: Migration =
        object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `synced_file` (`path` TEXT NOT NULL, `path_key` TEXT NOT NULL, " +
                        "`size` INTEGER NOT NULL, `modified_ms` INTEGER NOT NULL, `first_seen_ms` INTEGER NOT NULL, " +
                        "`synced_at` INTEGER NOT NULL, `downloaded` INTEGER NOT NULL DEFAULT 0, " +
                        "`date_applied` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`path`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_synced_file_path_key` ON `synced_file` (`path_key`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `phone_only_review` (`path` TEXT NOT NULL, `state` TEXT NOT NULL, " +
                        "`marked_at` INTEGER NOT NULL, PRIMARY KEY(`path`))",
                )
            }
        }

    val MIGRATION_8_9: Migration =
        object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sound_profile_new` (`song_id` INTEGER NOT NULL, " +
                        "`profiler_version` INTEGER NOT NULL, `features` BLOB NOT NULL, `source` TEXT NOT NULL, " +
                        "`file_size` INTEGER NOT NULL, `analysed_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`song_id`, `profiler_version`))",
                )
                db.execSQL(
                    "INSERT INTO `sound_profile_new` " +
                        "(`song_id`, `profiler_version`, `features`, `source`, `file_size`, `analysed_at`) " +
                        "SELECT `song_id`, `profiler_version`, `features`, `source`, `file_size`, `analysed_at` " +
                        "FROM `sound_profile`",
                )
                db.execSQL("DROP TABLE `sound_profile`")
                db.execSQL("ALTER TABLE `sound_profile_new` RENAME TO `sound_profile`")
            }
        }

    val MIGRATION_9_10 =
        object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `album_cover` (`album_id` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                        "`file_name` TEXT, `checked_at` INTEGER NOT NULL, PRIMARY KEY(`album_id`), " +
                        "FOREIGN KEY(`album_id`) REFERENCES `album`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

    val MIGRATION_10_11 =
        object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `album_track` (`song_id` INTEGER NOT NULL, " +
                        "`album_id` INTEGER NOT NULL, `track_number` INTEGER NOT NULL, " +
                        "`disc_number` INTEGER NOT NULL, PRIMARY KEY(`song_id`), " +
                        "FOREIGN KEY(`song_id`) REFERENCES `song`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`album_id`) REFERENCES `album`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_album_track_album_id` ON `album_track` (`album_id`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `album_track_lookup` (`album_id` INTEGER NOT NULL, " +
                        "`found` INTEGER NOT NULL, `checked_at` INTEGER NOT NULL, `signature` TEXT NOT NULL, " +
                        "PRIMARY KEY(`album_id`), FOREIGN KEY(`album_id`) REFERENCES `album`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

    val MIGRATION_11_12 =
        object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `style` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song_style` (`song_id` INTEGER NOT NULL, " +
                        "`style_id` INTEGER NOT NULL, `margin` REAL NOT NULL, PRIMARY KEY(`song_id`), " +
                        "FOREIGN KEY(`song_id`) REFERENCES `song`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

    val MIGRATION_12_13 =
        object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `album_track_lookup` ADD COLUMN `tracks_known` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `album_missing_track` (`album_id` INTEGER NOT NULL, " +
                        "`track_id` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, " +
                        "`track_number` INTEGER NOT NULL, `disc_number` INTEGER NOT NULL, " +
                        "`duration_sec` INTEGER NOT NULL, `hidden` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`album_id`, `track_id`), FOREIGN KEY(`album_id`) REFERENCES `album`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

    val ALL: Array<Migration> =
        arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
        )
}
