# 0149: The app keeps the old profiler version until the new one covers the library

Date: 2026-12-30 · Status: proposed · amends 0058, 0128, 0140

**Context.** Every query asked for the version of the one profiler, and `sound_profile` had one row per song. The day version 2 shipped, the sound space would be empty and the whole library queued on the phone (about 20 hours).
**Decision.** Schema v9 keys `sound_profile` by `(song_id, profiler_version)`. All readers use one active version: the newest readable V where in-library songs with a current profile of an older version and none of V are at most 2 % of the library. The importer accepts every readable version; sync does not fetch an unreadable one and says so.
**Queue.** The phone writes its own version, always the newest readable. A song waits for the computer, and counts as analysed, while it has a current `mac` profile of the active version or later that is older than the phone's. Songs with only an older `phone` profile are queued after songs with none. After the switch nothing waits.
**End of the wait.** Once a whole export of the phone's own version has been imported and matched something, by sync or by hand, nothing waits: what it did not bring is queued.
**Clean-up.** After an import or a batch, once a newer version is active, older rows are deleted in one transaction, only for songs that have a current row of the active one. The debug consistency report reads the phone's own version.
**No way back.** A switch that deleted rows is remembered, so songs returning with only an old row don't bring the old version back.
**Known limits.** A song analysed on the phone with v2 while v1 is active has no usable profile until the switch. A by-hand import of an export the analyser has not finished counts as whole. The analysis scripts read version 1 only.
**Consequences.** Schema v9 means the app can't be downgraded without restoring a backup.
