# 0169: The period's top songs play as their own source, `stats`

Date: 2026-12-30 · Status: proposed

**Context.** Stats and the story play a period's 50 most played songs. The log should say they were played from there.
**Decision.** A new `PlaySource.STATS("stats")`, treated like `TOP100` everywhere: list order, not app-chosen for taste,
no refill of its own, shuffle reorders it as any list. "Playing from" says "Your top songs".
Stats counts the plays whatever their source (ADR 0089).
**Alternatives.** Logging them as `top100`: it would claim a list that was not played.
**Consequences.** An older app crashes reading such a row (`PlaySource.fromWire`). After the first such play,
going back needs a backup made before this install.
