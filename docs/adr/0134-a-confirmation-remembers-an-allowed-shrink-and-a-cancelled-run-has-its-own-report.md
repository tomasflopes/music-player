# 0134: A confirmation remembers an allowed shrink, and a cancelled run has its own report

Date: 2026-12-23 · Status: proposed · Amends 0128, 0133

**Context.** A manifest that both shrank and replaces more than 200 songs looped: the confirmation did not carry the allowed shrink, so the next run was refused again. Every cancellation was also reported as a lost connection.

**Decision.** `NeedsConfirmation` and the saved `Confirm` hold `shrinkAllowed`. `WorkManagerSyncController.confirm` adds the shrink override when the saved question for the same manifest key has it. Another key asks both again.
**Cancel.** A `CancellationException` saves `CANCELLED` when `stopReason` is `STOP_REASON_CANCELLED_BY_APP`, else `LOST`. Checked on the API 37 emulator with the real WorkManager: the reason is already set when the coroutine is cancelled, both for `cancelWorkById` and for the notification's cancel `PendingIntent`.
**Messages.** A completed run also names recovered songs, songs not synced and a failed profiles step.
**Consequences.** Old saved JSON decodes both new flags as false. `stopReason` needs API 31, below the app's minimum.
