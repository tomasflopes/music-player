# 0121: Write access is a write grant on the picked music folder, through DocumentsContract

Date: 2026-12-18 · Status: accepted · Extends 0005, 0120

**Context.** Sync must add, replace and delete MP3s in the music folder. A spike compared four ways on the emulator and on the owner's Galaxy S24 (Android 17): all files access, MediaStore write requests (two kinds) and a write grant on the folder from the system picker.

**Decision.** The app writes only through the write grant on the music folder it already picks (ADR 0005), with `DocumentsContract` in `SafLibraryWriter` behind the `LibraryWriter` port in `:core:sync`. Every create, delete and rename is checked to be inside the folder. No all files access, no MediaStore write requests, no `java.io.File`. The picker in `MainActivity` stays read only until slice 4 asks for the write flag.

**Consequences.** Android itself keeps a faulty app inside the folder; all files access does not. MediaStore requests need a dialog per batch and a cut-off write leaves half a song. On the phone: 100 replaces took 22.9 s (with the spike's extra checks), 100 deletes 7.1 s, MediaStore rows were right 100 of 100, and the same `song.id` was kept. Odd names are stored as asked, except `?`, which Android changes to `_`: the writer refuses that name. Documents are found by id, never by listing a folder, not even for a new name: emulated storage is case-insensitive, so a missing id means the name exists in no case. Adding a song to a 1,121-song folder listed it once or twice, about 4 s per song on the phone; with lookups by id only it makes 0 children queries (contract check; emulator: 100 adds took 5.8 s with 1,200 files in the folder and 5.0 s with 100).

**Phone run of the real writer (2026-12-18, `c1d1923`).** Contract 12 of 12; 100 replaces 23.5 s, 100 adds 16.5 s, 100 deletes 7.7 s; with 1,200 files in the folder replaces 26 to 32 s and adds 16.4 s, no children queries. **Dropping write is not a revocation.** The picker's grant stays persistable for read and write, so after "Drop write access" the app can take the write flag back without any prompt (seen on the phone). Only revoking the folder grant or reinstalling removes it.
