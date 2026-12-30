# 0149: The app keeps the old profiler version until the new one covers the library

Date: 2026-12-30 · Status: proposed · amends 0058, 0128, 0140

**Context.** Every query asked for the version of the one profiler, and `sound_profile` had one row per song. The day version 2 shipped, the sound space would be empty and the whole library queued on the phone (about 20 hours).
**Decision.** Schema v9 keys `sound_profile` by `(song_id, profiler_version)`. All readers use one active version: the newest readable V where in-library songs with a current profile of an older version and none of V are at most 2 % of the library. The importer accepts every readable version; sync does not fetch an unreadable one and says so.
**Queue.** The phone writes its own version, always the newest readable. A song waits for the computer, and counts as analysed, while it has a current `mac` profile of the active version or later that is older than the phone's. Songs with only an older `phone` profile are queued after songs with none. After the switch nothing waits.
**Clean-up.** After an import or a batch, once a newer version is active and in use by some song, older rows are deleted in one transaction. The debug consistency report reads the phone's own version, not the active one.
**Known limits.** A song analysed on the phone with v2 while v1 is active has no usable profile until the switch. Songs with a `mac` v1 profile that the computer never delivers in v2 (removed there, or failing) wait; more than 2 % of them block the switch. The analysis scripts read version 1 only.
**Consequences.** Schema v9 means the app can't be downgraded without restoring a backup.
