---
phase: 02-storage-session-gate-server-setup
plan: "03"
subsystem: ui
tags: [compose, navigation3, accessibility, setup]
plan_head_before: cc69545451b80bfd188abcfd220a0dc052d48dda
plan_head_after: 5bb2782d283f482604a77a363c6376c011cf4d14
requirements-completed: [SETUP-01, SETUP-02, ARCH-02]
---

# Phase 02 Plan 03 — Setup and Session Navigation

- Added a scrollable server form with a URL preview, inline errors, cancellable probes, and explicit cleartext, compatibility, and redirect confirmations.
- Added the offline loading gate and the Login and Files placeholders. Returning from the Change server form leaves the saved profile in place until an edit succeeds.
- A buffered navigation channel retains save completion while a configuration change recreates the destination collector. Navigation reconciles the restored stack against persisted session state before rendering a destination.
- JVM tests cover setup state and navigation policy. Device UAT covers live setup, restoration, rotation, accessibility, and launcher behavior.
