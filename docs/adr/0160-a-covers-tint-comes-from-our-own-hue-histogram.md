# 0160: A cover's tint comes from our own hue histogram

Date: 2026-12-30 · Status: proposed

**Context.** The mini-player, Home's cards and Now playing take a colour from the cover, with light text and the orange on it.
**Decision.** `CoverTints` reads the cover at 32 px and one pure function picks the heaviest of 24 hue bins (with its neighbours), ignoring dull and dark pixels; under 8 % colour it is grey. Saturation and lightness are fixed, and lightness drops until text reaches 9:1 and the accent 4.5:1. A song without a cover, or whose read fails, takes its initials tile's colour. Only tints from a real cover stay in memory, at most 500, one computation per album or song.
**Alternatives.** The Palette library: a dependency whose swatches still need the contrast step. Storing tints: a database change for something cheap to redo.
**Consequences.** Contrast holds for any cover. A cover changed by a rescan keeps its tint until the process restarts.
