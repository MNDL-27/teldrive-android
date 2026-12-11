---
phase: 03-authentication-flow
plan: "05"
status: complete
requirements: [AUTH-01, AUTH-02, AUTH-03, LEGACY-02]
---

# Phase 3 Plan 05 — Login Screen and Session Navigation

The Login destination now displays Telegram QR sign-in for both server families and API key or Bearer JWT sign-in for modern servers. QR starts on tap. The same attempt survives a switch to Telegram, handles two-step verification and rotation, and closes on cancellation or server change. The `tg://login` target is checked before use, and the clipboard fallback marks the link sensitive.

Successful server verification saves the credential through the encrypted store and opens Files. An expired session returns to sign-in with the saved server and a notice held in the Login ViewModel. The Change server action cancels active authentication before opening the server edit form.

The QR renderer uses the existing ZXing matrix to draw whole-pixel modules with a white quiet zone. The implementation reuses the Phase 2 layout and semantic announcements. The plan's device checks remain pending. [Phase verification](03-VERIFICATION.md) · [Device acceptance checklist](03-UAT.md)
