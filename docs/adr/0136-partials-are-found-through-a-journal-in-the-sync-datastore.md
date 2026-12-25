# 0136: Partials are found through a journal in the `sync` DataStore

Date: 2026-12-25 · Status: proposed · Amends 0122

**Context.** `SafLibraryWriter.partials()` listed every folder: about 55 s for 14,247 songs, at the start of every sync.
**MediaStore.** On API 37 a real partial written through the grant has a `MediaStore.Files` row that the shell sees, but the app gets 0 rows, as it holds only `READ_MEDIA_AUDIO`. It cannot be used.
**Decision.** `PartialJournal` (port in `:core:sync`) records each partial before it is created and drops it after commit or discard. Entries are keyed by the writer's own folder (tree document id and base). `partials()` looks up only those documents and reads their sizes. An entry with no file goes, unless the music root cannot be read.
**Storage.** One JSON string set in the existing `sync` DataStore. No Room table: it holds a few entries and needs no migration.
**Consequences.** If the journal is lost (app data cleared), an old partial can stay on disk. No song is lost: a missing song is downloaded again, and a partial of the same version is replaced.
