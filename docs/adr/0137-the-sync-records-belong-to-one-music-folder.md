# 0137: The sync records belong to one music folder

Date: 2026-12-25 · Status: proposed · Amends 0128

**Context.** Only an empty `synced_file` or more than 200 replaces asked. After picking another folder the old records made every song look missing, so the library was downloaded with no question.
**Decision.** `SyncMetaStore` keeps the `treeUri` the records belong to. When the current root differs (or none is saved while records exist), the run plans with no records and no kept songs, so it asks as a first sync and the shrink guard does not apply. Partial recovery records nothing in that state.
**After confirmation.** Bookkeeping forgets all records and review rows, records the matched songs, then saves the root. A crash in between asks again.
**Consequences.** Going back to an earlier folder asks again, and its kept choices are gone. Installs from before this decision ask once.
