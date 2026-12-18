# 0124: A scan requested while one runs queues exactly one more

Date: 2026-12-18 · Status: accepted

**Context.** `WorkManagerScanController` enqueued `library-scan` with `KEEP`, so a request made while a scan ran was dropped. A scan takes about 13 s on the phone. A song changed in that window was seen only at the next scan, found in the write spike's phone run.

**Decision.** `ScanRequestRule.decide(running, waiting)` in `:core:sync` is pure: START when none runs or waits, QUEUE_ONE_MORE when one runs and none waits, NOTHING when one already waits. The controller reads `getWorkInfosForUniqueWork` and queues the extra scan with `APPEND_OR_REPLACE`, so it starts after the current one. At most one scan waits.

**Consequences.** A change made during a scan is always seen by the next one. A burst of requests costs at most two scans. The check and the enqueue run in a mutex, so two quick requests cannot both start.

**Phone run (2026-12-18).** Same-size replace (3 of 3) and History pass; both timed out before the change.
