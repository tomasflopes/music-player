# 0140: The sound space is rebuilt when the profiles change

Date: 2026-12-30 · Status: proposed · Amends 0069

**Context.** The space was built once per process, so songs that arrived by sync, import or phone analysis stayed out of radio, mixes and Discover until a restart.
**Decision.** `space()` reads a stamp (count and newest `analysed_at` of the rows it would load) and returns the kept space while the stamp is the same, else rebuilds under the lock. The stamp is read before the rows.
**Alternatives.** A Room observer or background rebuild: phone analysis writes one row at a time, so it would rebuild for every row, asked or not. An explicit invalidate call: every writer has to remember it.
**Limits.** One song leaving and another with an older profile coming back in the same interval keeps the stamp, and so does a clock set back; the next profile write or a restart fixes it.
