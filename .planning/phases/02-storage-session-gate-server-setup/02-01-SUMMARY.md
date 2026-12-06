---
phase: 02-storage-session-gate-server-setup
plan: "01"
subsystem: storage
tags: [datastore, tink, android-keystore, session]
plan_head_before: d893e27f4140c3a4e5effefb8b9270c7b4293965
plan_head_after: ef069c23725ce3bc2266dbf82c0c3caa18a2e141
requirements-completed: [ARCH-02, SETUP-02]
---

# Phase 02 Plan 01 — Storage and Session

- Added JSON DataStore profiles and Tink AES-GCM credential persistence. Android Keystore wraps the encrypted data keyset.
- Added backup exclusions, bounded credential recovery, and offline session hydration. Profile changes clear credentials before committing the new server URL.
- Profile and credential generations scope 401 invalidation to the session that supplied the request credential.

All 21 JVM tests passed, including storage reload, corruption recovery, offline routing, failed profile writes, and stale 401 handling. Android lint, APK assembly, formatting, and the FOSS dependency check passed on retry with a smaller Gradle heap. Physical Android Keystore verification remains a Phase 2 UAT item.

Keystore provider exceptions now use the bounded recovery path during reset.
