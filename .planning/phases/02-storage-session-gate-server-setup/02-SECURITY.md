---
phase: 02-storage-session-gate-server-setup
verified: 2026-12-06T14:54:34Z
status: verified
asvs_level: 1
threats_open: 0
---

# Phase 02 Security Verification

The planned mitigations were checked against the implementation and local test evidence. Device-backed Keystore recovery also appears in UAT.

| Threat | Mitigation and evidence |
|---|---|
| T-02-01 | AES-GCM data keyset encryption uses Android Keystore on the IO dispatcher. CredentialStoreTest verifies real Tink AEAD payloads. |
| T-02-02 | Manifest and backup XML exclude the credential payload and keyset from cloud backup and device transfer. |
| T-02-03 | Profile and credential tests verify malformed, truncated, tampered, and wrong-key recovery. Credential reset is coordinated outside the DataStore callback. |
| T-02-04 | Session and interceptor tests verify server-change ordering and generation-based compare-and-clear, including an identical reinstalled secret. |
| T-02-05 | URL tests reject embedded credentials, invalid schemes, and deep API routes. Host tests cover LAN ranges, numeric edge cases, and IPv6 literals. |
| T-02-06 | Both clients disable redirects. Local HTTP and TLS fixtures verify credential non-forwarding. Probe tests verify downgrade and third-party rejection. |
| T-02-07 | The runtime interceptor fails before network I/O without active configuration or required remote HTTP consent. |
| T-02-08 | One active request snapshot binds origin, path, credential, and generations. Tests verify route exclusions, caller headers, log redaction, and 401 handling. |
| T-02-09 | Health adapter tests verify contract parsing, numeric minimum version, malformed response handling, and redirect classification. |
| T-02-10 | ViewModel and repository tests confirm an unapproved remote HTTP probe performs no network call. |
| T-02-11 | Setup ViewModel tests cover cancellation, duplicate submit, and explicit redirect and compatibility decisions. |
| T-02-12 | The UI uses typed resource errors and normalized URL values. It does not surface raw HTTP bodies. |
| T-02-13 | Navigation checks restored session state before rendering a destination, with pure policy tests guarding root and edit stack behavior. |
| T-02-14 | Lint and APK assembly verify the launcher and theme references. |
| T-02-SC | Pinned dependencies, OpenAPI digest checks, generated-code compilation, and runtime dependency policy passed. |
