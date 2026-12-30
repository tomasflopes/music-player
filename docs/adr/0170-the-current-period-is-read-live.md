# 0170: The current month and year are read live, and saved state does not name them

Date: 2026-12-30 · Status: proposed · Amends 0167

**Context.** Read once, the current month stayed after midnight: a period was listed twice and the sheet crashed.
**Decision.** `StatsViewModel` reads the injected clock each time the screen resumes and at each local midnight while
it is resumed. The lists of months and years come from that one reading. Saved state holds nothing for the current
month, a marker for the current year, and a key only for another period.
**Alternatives.** A time-change broadcast receiver: more OS surface, and resume already covers a manual clock change.
**Consequences.** Choosing the current month is following it. A period that closes while the screen stays in front
gets its story card at the next resume.
