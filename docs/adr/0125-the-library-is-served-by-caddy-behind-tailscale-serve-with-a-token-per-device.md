# 0125: The library is served by Caddy behind tailscale serve, with a token per device

Date: 2026-12-18 · Status: proposed · Extends 0117, 0118

**Context.** Phones and the MacBook fetch `manifest.json`, `profiles.jsonl` and the songs from the mini (ADR 0117). Downloads must resume and streams must seek, so Range is needed. The mini is reachable only on the tailnet, but any tailnet device should not get the library without being named.

**Decision.** `tailscale serve --bg --https=8443 http://127.0.0.1:8181` gives HTTPS on the tailnet name (`https://macminis-mac-mini.tail215567.ts.net:8443`); Vaultwarden keeps 443. Caddy's `file_server`, bound to `127.0.0.1:8181` and run by launchd (`com.mini.music-server`), serves `/manifest.json`, `/profiles.jsonl` from `publish/` and `/music/<path>` from `Music/`, hiding dotfiles. Each device has its own bearer token in `serve/tokens.caddy`; anything else gets 401, unknown paths 404. `tailscale serve` pointing at the folders was rejected: it cannot check a token per device.

**Consequences.** Measured 2026-12-18: ETag with 304; Range with 206 and `Content-Range`; a range at or past the size gives 416 with `bytes */<size>`; `If-Range` with an ETag or with the HTTP date of the manifest's `modified_ms` gives 206 when the file is unchanged and the whole file (200) when not; `Last-Modified` equals `modified_ms` to the second; no compression (the manifest is 1.9 MB); 401 and 404 have empty bodies; NFC and NFD spellings of a path both resolve (APFS). Cutting a device off is removing its line and restarting Caddy. Operations are in `docs/server/README.md`.
