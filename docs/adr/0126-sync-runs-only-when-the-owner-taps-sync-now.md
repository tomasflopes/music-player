# 0126: Sync runs only when the owner taps "Sync now"

Date: 2026-12-18 · Status: proposed · Extends 0117, 0120 · Amended by 0133 (constraints)

**Context.** The first plan was a background sync every 6 hours. The mini is reached only through Tailscale, which is usually off on the phone, and music is added once or twice a week (owner, 2026-12-16).

**Decision.** There is no periodic or automatic sync. "Sync now" in Settings enqueues one unique `SyncWorker` (WorkManager, `KEEP`), constrained to an unmetered network by default (setting: Wi-Fi only or any network) and storage not low. It is a worker so a long download goes on with the app closed. It starts by fetching the manifest with a short timeout and stops without changing anything when that fails, with one message per cause: mini unreachable (asks to turn on Tailscale, with a button that opens it), no Wi-Fi under "Wi-Fi only", token refused (401).

**Consequences.** No queue of changes is kept: each sync compares the whole manifest with the phone, so it picks up everything published since the last one. Nothing uses the network unless the owner taps. Songs added on the mini reach the phone only after a publish (daily at 04:17, or by hand) and a tap.
