# 0159: Figtree is bundled as the app's typeface

Date: 2026-12-30 · Status: proposed

**Context.** The redesign needs one typeface with heavy weights, and the app downloads nothing.
**Decision.** `res/font/figtree.ttf`, one variable file (`wght` 300 to 900), with weights 400 to 800 picked through `FontVariation`; every style in `Type.kt` uses it. Licence: SIL OFL 1.1, shipped as `assets/licenses/figtree-OFL.txt`.
**Alternatives.** Five static files: larger and more to keep in step. Downloadable fonts: need Play services and the network. The system font: not the design.
**Consequences.** The file is 62 KB (less compressed in the APK). Weights above 800 render as 800.
