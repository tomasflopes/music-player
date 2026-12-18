# 0129: Recently added uses the server's first-seen date, for songs that sync downloaded

Date: 2026-12-18 · Status: proposed · Extends 0021, 0050, 0128

**Context.** `song.date_added` is the file's date from MediaStore and the scan never overwrites it. A downloaded song gets the download time, so a first sync would not show when a song really arrived on the server. The opposite risk: writing the server's date to every matched song would put all 14,000 in Recently added.

**Decision.** Only songs that sync downloaded (`synced_file.downloaded = 1`) get `date_added = first_seen_ms / 1000` (epoch seconds). Songs already on the phone keep their `date_added` when first matched, and a replace keeps the old record's flags, so it keeps its date too. `RoomRecentlyAddedDates` runs after the scan, matches `song.path = musicRoot.relativePath + record.path` (then ignoring case), writes the date and sets `date_applied = 1` in one transaction. A record with no `song` row yet stays pending and heals on a later run.
**Consequences.** This is the one exception to "the scan never overwrites `date_added`": `SongScanDao.setDateAdded` is the only writer besides the scan's insert, and only this class calls it. No foreign key from `synced_file` to `song`, as ADR 0037.
