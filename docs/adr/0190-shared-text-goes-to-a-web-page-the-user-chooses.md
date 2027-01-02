# 0190: Shared text goes to a web page the user chooses

Date: 2027-01-02 · Status: proposed · Extends 0130, 0135

**Context.** The owner adds songs through a private web page with a box that takes a video link.
**Decision.** Library sync holds an optional "Add music page" (`https`, no path), with the sync settings, not secret and never logged. The app is a share target for `text/plain` ("Add music"): an activity without a screen opens `<page>/?add=<text>` in the browser, the text URL encoded and cut to 500 characters. It does not read the link, download, or touch the player.
**Network.** This is not a new network use (ADR 0130): the app opens no connection, it hands an address to the browser, on a tap in the share sheet or on "Open".
**Consequences.** The shared text ends up in the browser's history and at the page's server. Any app can call the share activity; the most it can do is open the user's own page with its text.
