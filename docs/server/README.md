# Library server on the Mac mini (runbook)

The mini publishes the music library read-only to the phone and the MacBook over Tailscale (ADRs 0117 to 0119, 0125). Never write a token into this repo, a doc or a chat.

## Where things are (on the mini, user `mini`)

| What | Where |
|---|---|
| Library (source of truth) | `~/server/music/Music/` |
| Published files | `~/server/music/publish/manifest.json`, `profiles.jsonl`, `state/` (not served) |
| Publish script | `~/server/music/bin/publish.sh` (sets `JAVA_HOME` and `PATH` for launchd) |
| Analyser | `~/server/analyser/bin/analyser` |
| Caddy config | `~/server/music/serve/Caddyfile`, `serve/tokens.caddy` (owner-only files) |
| Tokens | `serve/token-phone`, `serve/token-macbook`; the MacBook's copy is `~/.config/music-player/server-token` on the MacBook |
| Logs | `~/server/music/logs/last-run.log` (latest publish), `publish.log` (changes and errors only), `com.mini.music-*.err.log` |
| launchd agents | `~/Library/LaunchAgents/com.mini.music-server.plist` (Caddy, kept alive), `com.mini.music-publish.plist` (daily 04:17) |

Address: `https://macminis-mac-mini.tail215567.ts.net:8443` (tailnet only), from `tailscale serve --bg --https=8443 http://127.0.0.1:8181`. Vaultwarden keeps 443, and 8444 and 8445 belong to other services.

Paths: `/manifest.json`, `/profiles.jsonl`, `/music/<path relative to Music/, URL-encoded>`. A missing or wrong token gets 401; any other path gets 404.

## Adding music

1. Copy MP3s into `~/server/music/Music/` (for example over the file share from the MacBook). A renamed or moved file is a new song for the phone.
2. Publish: `ssh mini 'server/music/bin/publish.sh'`, or wait for the 04:17 run.
3. On the phone: turn on Tailscale, then Settings → Library sync → "Sync now".

## Checks (from the MacBook, Tailscale on)

```sh
B=https://macminis-mac-mini.tail215567.ts.net:8443
H=$(mktemp); printf 'Authorization: Bearer %s\n' "$(cat ~/.config/music-player/server-token)" > "$H"
curl -s -H @"$H" -o /dev/null -w '%{http_code} %{size_download}\n' "$B/manifest.json"   # 200
curl -s -o /dev/null -w '%{http_code}\n' "$B/manifest.json"                            # 401
curl -s -H @"$H" -r 1000-1999 -o /dev/null -w '%{http_code}\n' "$B/music/<encoded path>"  # 206
rm -f "$H"
```

From the phone's browser, `$B/manifest.json` without a token should give 401.

## Operations

- **Publish failed or was refused:** read `logs/last-run.log`. The guard refuses an empty folder always and fewer than 90 % of the last published count unless `--allow-shrink` is passed (only after a real clean-up). A missing ffmpeg stops the run. Nothing alerts on failures yet.
- **Restart Caddy:** `launchctl kickstart -k gui/$(id -u)/com.mini.music-server`.
- **Turn the music server off:** `tailscale serve --https=8443 off` (Caddy keeps running on localhost). Back on: the `tailscale serve` command above.
- **Cut a device off:** remove its line from `serve/tokens.caddy`, restart Caddy, delete its token file.
- **New token:** `openssl rand -hex 32 > serve/token-<device>` (mode 600), add `header Authorization "Bearer <token>"` inside `@authorized` in `tokens.caddy`, restart Caddy, then put it on the device without printing it.
- **Run publish by hand with other options:** `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home PATH=/opt/homebrew/bin:$PATH ~/server/analyser/bin/analyser publish --root ~/server/music/Music --out ~/server/music/publish [--allow-shrink]`.
- **Update the analyser:** build `:tools:analyser` from a merged commit and replace `~/server/analyser`, then run publish once and read the log.
