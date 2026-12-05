---
phase: 01
review: 01-REVIEW.md
titles: json
findings:
  - id: WR-01
    severity: warning
    disposition: open
    title: "Query-parameter credentials are not redacted by the debug HTTP logger"
  - id: WR-02
    severity: warning
    disposition: open
    title: "The credentialed-redirect policy has no enforcement point in code"
  - id: WR-03
    severity: warning
    disposition: open
    title: "The provenance gate does not enforce the four-field contract it documents"
  - id: IN-01
    severity: info
    disposition: open
    title: "`importMappings` is a self-mapping no-op"
  - id: IN-02
    severity: info
    disposition: open
    title: "The container's \"same defaults\" claim does not hold across build variants"
  - id: IN-03
    severity: info
    disposition: open
    title: "Launch-shell strings are hardcoded and the backend release literal is duplicated"
  - id: IN-04
    severity: info
    disposition: open
    title: "GitHub Actions are pinned to mutable tags"
  - id: IN-05
    severity: info
    disposition: open
    title: "The CI job has no timeout"
  - id: IN-06
    severity: info
    disposition: open
    title: "The wrapper check does not cover the `gradlew` script it executes"
  - id: IN-07
    severity: info
    disposition: open
    title: "The configuration-cache TODO's exit condition has already been met"
  - id: IN-08
    severity: info
    disposition: open
    title: "The launcher icon has no adaptive-icon form"
open: 11
total: 11
recorded: 2026-12-04T23:23:48.952Z
---

# Phase 01: Code Review Disposition

| Finding | Severity | Disposition | Source |
|---------|----------|-------------|--------|
| WR-01 | warning | open | - |
| WR-02 | warning | open | - |
| WR-03 | warning | open | - |
| IN-01 | info | open | - |
| IN-02 | info | open | - |
| IN-03 | info | open | - |
| IN-04 | info | open | - |
| IN-05 | info | open | - |
| IN-06 | info | open | - |
| IN-07 | info | open | - |
| IN-08 | info | open | - |

Dispositions: `open` (recorded, not yet triaged), `fixed`, `skipped`, `deferred`.
Set `deferred` by hand and put the reason in the Source cell; both are preserved. A `|` in the reason is kept as prose and escaped on the next run.
Re-running the gate keeps every row it can. A row the current review no longer reports is kept and its Source cell flagged, so a finding does not leave this record silently. ONE exception: when a finding id is REUSED by a different finding, the earlier decision cannot keep a row — the id is taken — and it is dropped. A RECORDED decision (anything but `open`) is named on the console when that happens; a row still at `open` is replaced silently, because `open` records no decision to lose.
