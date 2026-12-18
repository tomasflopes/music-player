# 0130: The offline rule is amended for library sync

Date: 2026-12-05 · Status: accepted (owner) · Extends 0028, 0126

**Context.** The app was offline except for artist photos (ADR 0028). Library sync (phase 9) needs the network to read the owner's own server over Tailscale.

**Decision.** The network is used for two things only: artist photos (ADR 0028) and library sync. Each can be switched off in Settings. Sync uses Wi-Fi only by default, runs only on "Sync now" (ADR 0126), and needs Tailscale on the phone. Nothing else in the app opens a connection.
**Consequences.** The network guard (ADR 0028) allows OkHttp in `:app` for these two uses. Playback, scoring, mixing and search stay offline.
