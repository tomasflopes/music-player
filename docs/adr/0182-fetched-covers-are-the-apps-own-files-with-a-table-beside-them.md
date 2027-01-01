# 0182: Fetched covers are the app's own files with a table beside them

Date: 2027-01-01 · Status: proposed · database version 10

**Context.** A fetched cover has to work offline for good, and the MP3 files are never written.
**Decision.** Table `album_cover(album_id, kind, file_name, checked_at)`, cascading from `album`; kinds `fetched`, `chosen`, `none_found`, `hidden` (stored upper case). Pictures are files with a unique name each: `files/album_covers` for fetched, `files/album_covers_chosen` for the owner's choices, which the backup copies (a gallery image is copied once, as a JPEG of at most 1000 px). A cover in the song's file wins, then one of its album's files, then the kept picture. The worker never replaces a choice, removes files no row points to, and writes rows every 5 s so the library is not mapped once per cover. The app does not delete album rows, so the worker also drops `fetched` and `none_found` rows of albums without a song in the library; choices stay for when the album returns.
**Alternatives.** Coil's disk cache (can be evicted). Writing into the MP3s (ruled out).
**Consequences.** 50 to 100 MB of files; after a restore the missing fetched ones are fetched again.
