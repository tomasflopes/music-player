# 0167: Stats is one screen with a stepper over the periods

Date: 2026-12-30 · Status: proposed · Amends 0091, 0114

**Context.** Stats had three views and a page per past period, in equal cards; the owner checks it often.
**Decision.** One screen shows one month or year, picked by a Month / Year switch, a stepper and a sheet of all periods.
The period lives in saved state. A tap on the Stats tab while it shows returns to the current month, at the top.
Sections stay registered `WrappedCard`s sorted by `order`; each draws its own form, without a shared frame.
New songs and comeback are one section, so they can stand side by side. The `WrappedScreen` route is gone.
**Alternatives.** Keeping the page per period: two ways to the same numbers.
**Consequences.** A new section is still one class and one binding; its form is its own to keep in line.
