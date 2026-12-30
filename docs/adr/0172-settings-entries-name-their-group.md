# 0172: Settings entries name their group; the screen draws groups and still names no entry

Date: 2026-12-30 · Status: proposed · Amends: 0019

**Context.** Settings listed its built-in rows under two headings and every registered entry after them, under no heading.

**Decision.** `SettingsEntry.group` is a required property of the enum `SettingsGroup`. The screen draws the enum's groups in
order, one card each, built-in rows first, then entries by order and id. It still names no entry. Empty groups are
not drawn. Debug entries use a Debug group, last.

**Consequences.** An entry without a group does not compile. A new group is a new enum value.
