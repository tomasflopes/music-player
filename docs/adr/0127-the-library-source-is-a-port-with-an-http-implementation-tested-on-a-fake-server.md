# 0127: The library source is a port with one HTTP implementation, tested on a fake server

Date: 2026-12-18 · Status: proposed · Extends 0028, 0117, 0125, 0126

**Context.** Sync reads `manifest.json`, `profiles.jsonl` and songs from the server (ADR 0125) and must resume a cut download, tell failures apart for the messages of ADR 0126, and be testable without the server or a phone.

**Decision.** `:core:sync` holds the `LibrarySource` port (manifest, profiles, song from a byte offset), `SourceResult` and `SourceFailure` (unreachable, unauthorized, not found, range not satisfiable, status, interrupted, bad manifest), and `SongDownloader`, which writes through `LibraryWriter`. `HttpLibrarySource` in `:app` (the only module the network guard lets use OkHttp, ADR 0028) implements it with OkHttp: bearer token, `If-None-Match`, `Range` with `If-Range` set to the HTTP date of the manifest's `modified_ms`, path segments percent-encoded by `HttpUrl`. `FakeLibraryServer` (MockWebServer, as measured in ADR 0125) is a test fixture shared by JVM tests, instrumented tests and the debug screen. `LibrarySourceContract` runs on `FakeLibrarySource` and on `HttpLibrarySource`.

**Download rules.** Before a commit the body's total size equals the manifest's and `Last-Modified` equals `modified_ms` to the second, else the outcome is `Changed`: nothing is committed and the partial is discarded. A 200 to a resume restarts from 0; a 206 that starts anywhere but the partial's size is `Changed`. 416 at the file's size commits a whole partial; at a smaller size it restarts once from 0; a different size on the server is `Changed`. A broken stream keeps the partial (`Interrupted`). After every commit and delete `MediaIndexer` refreshes the path (`AndroidMediaIndexer`: `scanFile`, 30 s limit, primary volume only); its failure is a result, never a failed song.

**Network rules.** Only a failed call (DNS, connect, TLS, a timeout before the response) is `Unreachable`; a broken body is `Interrupted`; any other exception from the caller, such as a full disk or a lost grant, propagates unchanged. Redirects are never followed (a 3xx is `HttpStatus`), and `HttpLibrarySource` refuses to exist unless the URL is `https` or `http` to loopback (the fake server). Timeouts: manifest call 15 s, connect 5 s, read 30 s, no call limit on songs.

**Wiring.** `:app` provides the `@Singleton` sync `OkHttpClient` (no cache, separate from Coil's) and `LibrarySourceFactory`. `:data` provides `MediaIndexer`, `PhoneSongRemover` and a `SongDownloaderFactory`, because a downloader needs the source of one sync: the sync worker calls `create(source)`.

**Consequences.** The song sync is a second network use besides artist photos, still only in `:app`, only on "Sync now" (ADR 0126). MockWebServer ships in `:core:sync` test fixtures only, never in a release dependency. A second source (for example a share) must pass the same contract. Token handling stays in `ServerAddress`, which hides it from `toString`.
