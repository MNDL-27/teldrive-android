---
phase: 02-storage-session-gate-server-setup
plan: "01"
subsystem: storage
tags: [datastore, tink, android-keystore, session]
plan_head_before: d893e27f4140c3a4e5effefb8b9270c7b4293965
plan_head_after: bab0bfc2bae0572d813649060107ac274134981b
requirements-completed: [ARCH-02, SETUP-02]
---

# Phase 02 Plan 01 — Storage and Session

- Added JSON DataStore profiles and Tink AES-GCM credential persistence. Android Keystore wraps the encrypted data keyset.
- Added backup exclusions, bounded credential recovery, and offline session hydration. Profile changes clear credentials before committing the new server URL.
- Profile and credential generations scope 401 invalidation to the session that supplied the request credential.

All 21 JVM tests passed, including storage reload, corruption recovery, offline routing, failed profile writes, and stale 401 handling. Android lint, APK assembly, formatting, and the FOSS dependency check passed on retry with a smaller Gradle heap. Physical Android Keystore verification remains a Phase 2 UAT item.
