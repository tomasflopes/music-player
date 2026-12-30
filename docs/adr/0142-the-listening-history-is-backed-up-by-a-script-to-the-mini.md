# 0142: The listening history is backed up by a script, to the mini

Date: 2026-12-30 · Status: proposed

**Context.** The play log is the only data that can't be rebuilt. The release build can't be read with `run-as`, and Android's own backup is off.
**Decision.** `scripts/backup-phone.sh` runs on the MacBook with the phone plugged in. It stops the app, installs a debug build over the release build, streams the app's data to `~/library/backup/music-player/` on the mini, checks it there (same database as on the phone, integrity, play count) and puts the same release APK back, also when a step fails. Nothing is kept on the MacBook.
**Why the data is safe.** Only `install -r` is used. A stopped app stays stopped through the installs, so the debug build never runs and never migrates the database.
**Alternatives.** Backup and restore inside the app: more code, and the owner doesn't need it. A list of plays by song path: phase 10 shares the log that way.
**Consequences.** Plays since the last backup are lost with the phone. Restoring is done by hand. On another phone, clear `media_store_id` in the restored `song` table before the first scan: `ScanPlanner` falls back to that number when a path is unknown, and could give one song's plays to another.
