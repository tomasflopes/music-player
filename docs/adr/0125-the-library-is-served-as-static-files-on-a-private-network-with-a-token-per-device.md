# 0125: The library is served as static files on a private network, with a token per device

Date: 2026-12-18 · Status: proposed · Extends 0117, 0118

**Context.** Phones and the computer fetch `manifest.json`, `profiles.jsonl` and the songs from the server (ADR 0117). Downloads must resume and streams must seek, so Range is needed. The server is reachable only on a private network, but any device on it should not get the library without being named.

**Decision.** A static file server on a private network serves `/manifest.json`, `/profiles.jsonl` and `/music/<path>` over HTTPS, hiding dotfiles. Each device has its own bearer token; anything else gets 401, unknown paths 404. Serving the folders without a server that checks a token per device was rejected.

**Consequences.** Measured 2026-12-18: ETag with 304; Range with 206 and `Content-Range`; a range at or past the size gives 416 with `bytes */<size>`; `If-Range` with an ETag or with the HTTP date of the manifest's `modified_ms` gives 206 when the file is unchanged and the whole file (200) when not; `Last-Modified` equals `modified_ms` to the second; no compression (the manifest is 1.9 MB); 401 and 404 have empty bodies; NFC and NFD spellings of a path both resolve (APFS). Cutting a device off is removing its token. What a server must offer is in `docs/library-server.md`.
