---
phase: 03-authentication-flow
plan: "04"
status: complete
requirements: [AUTH-03, LEGACY-02]
---

# Phase 3 Plan 04 — Authentication Clients and Session Controls

The production app container wires both authentication repositories, a WebSocket client with a 25-second ping interval, and a separate refresh client with its own dispatcher. All three runtime clients disable redirects and use `CookieJar.NO_COOKIES`. Debug logging redacts credential headers.

Sign-in and session requests keep the server profile generation captured when they start. A 401 can rotate the current modern token pair once and retry the original request. Concurrent responses share a refresh, and a late refresh cannot restore credentials after sign-out.

The Files destination now supports **Verify session**, **Sign out**, and **Change server**. It identifies the sign-in method, shows the server account name when available, and asks for confirmation before sign-out or a server reset.

The repository uses the existing pure Kotlin QR encoder from plan 03-01. The UI uses its matrix directly. [Phase verification](03-VERIFICATION.md)
