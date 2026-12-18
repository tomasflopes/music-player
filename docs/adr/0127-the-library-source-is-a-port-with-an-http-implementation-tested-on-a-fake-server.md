# 0127: The library source is a port with one HTTP implementation, tested on a fake server

Date: 2026-12-18 · Status: proposed · Extends 0028, 0117, 0125, 0126

**Context.** Sync reads `manifest.json`, `profiles.jsonl` and songs from the mini (ADR 0125) and must resume a cut download, tell failures apart for the messages of ADR 0126, and be testable without the mini or a phone.

**Decision.** `:core:sync` holds the `LibrarySource` port (manifest, profiles, song from a byte offset), `SourceResult` and `SourceFailure` (unreachable, unauthorized, not found, range not satisfiable, status, interrupted, bad manifest), and `SongDownloader`, which writes through `LibraryWriter`. `HttpLibrarySource` in `:app` (the only module the network guard lets use OkHttp, ADR 0028) implements it with OkHttp: bearer token, `If-None-Match`, `Range` with `If-Range` set to the HTTP date of the manifest's `modified_ms`, path segments percent-encoded by `HttpUrl`. The manifest call has a 15 s call timeout; song streams only a connect and read timeout. Only a broken body stream is `Interrupted` (`asInterruptible`); a disk error from the caller passes through. `FakeLibraryServer` (MockWebServer, as measured in ADR 0125) is a test fixture shared by JVM tests and the debug screen. `LibrarySourceContract` runs on `FakeLibrarySource` and on `HttpLibrarySource`.

**Consequences.** The song sync is a second network use besides artist photos, still only in `:app`, only on "Sync now" (ADR 0126). MockWebServer ships in `:core:sync` test fixtures only, never in a release dependency. A second source (for example a share) must pass the same contract. Token handling stays in `ServerAddress`, which hides it from `toString`.
