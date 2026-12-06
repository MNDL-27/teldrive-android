---
phase: 02-storage-session-gate-server-setup
plan: "02"
subsystem: networking
tags: [okhttp, retrofit, health, redirects, mockwebserver]
plan_head_before: 838847319fb0c6545077b9c2c2e2cba1b20517dc
plan_head_after: a6fa4c9ec4c82878fd6b5715cf9c86dbb1ab2501
requirements-completed: [SETUP-01, SETUP-02, ARCH-02]
---

# Phase 02 Plan 02 — Server Networking

- Normalizes LAN, Tailscale, and HTTPS server addresses and retains encoded reverse-proxy paths.
- Runs an unauthenticated health probe with a 10-second call timeout. Classifies version, compatibility, TLS, and redirect outcomes.
- Binds authenticated traffic to the active server and credential generation. Both Phase 2 OkHttp clients disable automatic redirects.
- Verifies the effective generated Retrofit path, log redaction, redirect non-forwarding for both credential types, and stale 401 handling with local fixtures.

JVM tests use the pinned OkHttp JVM artifact for the public suffix list and the test-only OkHttp TLS artifact for loopback HTTPS.
