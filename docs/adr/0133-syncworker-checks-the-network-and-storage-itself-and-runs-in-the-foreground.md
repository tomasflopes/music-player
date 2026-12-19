# 0133: `SyncWorker` checks the network and storage itself and runs in the foreground

Date: 2026-12-19 · Status: proposed · Amends 0126

**Context.** ADR 0126 constrained the worker to an unmetered network and storage not low. A constrained worker waits without a word, and the owner who tapped "Sync now" gets no message. A first sync can also outlast the roughly 10 minutes background work is allowed.

**Decision.** The unique work `library-sync` has no WorkManager constraints. The same checks run at the tap (`SyncController.syncNow`, except storage) and again at the start of the worker: disabled, not configured (no address or no readable token), no network, metered with "Wi-Fi only", storage below `spareBytes`. Each saves one `SyncReport` and returns success without a network call. A failed check keeps any pending question.
**Foreground.** The worker calls `setForeground` as a `dataSync` foreground service, with a low-importance `library-sync` channel, "<done> of <total>" progress and a Cancel action. If Android refuses the foreground start the run goes on without it.
**Rules.** `KEEP`: a second tap while one runs answers `AlreadyRunning` and enqueues nothing. A confirmation is a second run carrying the manifest's key (ADR 0128). There are no retries: an unexpected exception saves `Crashed` and fails. Cancellation saves `Lost`. The last run and the pending decision are saved in the `sync` DataStore for the screen. Progress goes out at most every 500 ms and always on the last file.
**Consequences.** Every cause has its own message (`SyncMessages`). The manifest declares `FOREGROUND_SERVICE_DATA_SYNC` and the `dataSync` type on WorkManager's `SystemForegroundService`.
