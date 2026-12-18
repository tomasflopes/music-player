# 0123: The phone's file list for sync comes from MediaStore.Files

Date: 2026-12-18 · Status: accepted · Extends 0005, 0120

**Context.** Sync compares the manifest with the MP3s on the phone. The audio lister of ADR 0005 misses files MediaStore does not read as audio: `HH/Corja - Nós.mp3` is an MP4 named `.mp3`.

**Decision.** `PhoneInventory` is implemented by `MediaStoreFilesInventory`: `MediaStore.Files` rows under the root's `RELATIVE_PATH`, display name ending in `.mp3` in any case and not in `.partial`. Paths are relative to the root and spelled as stored. A pending row or one without a size takes its size from the document through the grant. The mapping is a pure function with JVM tests. `MediaStoreSongLister` stays for the library scan.

**Consequences.** On the phone `MediaStore.Files` listed all 14,247 MP3s in 0.1 s. A file walk took 5 to 17 s and a SAF walk 55 to 64 s, and the walk needs all files access (ADR 0121). A file copied by adb and not yet scanned is seen with the right size. A file MediaStore never indexed is not seen.

**Phone run (2026-12-18).** `PhoneInventory` listed 14,261 files in 0.16 s, the same set as `MediaStore.Files` and a SAF walk, the two MP4s named `.mp3` included. One add in 400 got no MediaStore row within 120 s while a library scan and the sound profile batch ran, so the sync requests a MediaScanner scan of every committed file (slice 3).
