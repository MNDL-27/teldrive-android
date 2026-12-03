---
schema_version: 1
open_count: 1
waived_count: 0
fixed_count: 0
total_count: 1
last_updated: 2026-12-03T22:42:24.507Z
---

# Broken Windows Ledger

> Cross-phase defect register. With `workflow.windows_enforce` enabled, `/gsd-ship` blocks while `open_count > 0`.
> Waive with `gsd-tools windows waive <id> "<reason>"` (reason required).
> Mark fixed with `gsd-tools windows fixed <id>`.

| id | phase | kind | file | line | description | status | reason | recorded_at | resolved_at |
|----|-------|------|------|------|-------------|--------|--------|-------------|-------------|
| 1 | 01 | deviation | gradlew |  | PLAN 01-01 must_haves.artifacts requires the literal string GradleWrapperMain inside gradlew, but the SHA-256-pinned official Gradle 9.9.1 script bootstraps via -jar $APP_HOME/gradle/wrapper/gradle-wrapper.jar and the main class comes from the JAR manifest Main-Class: org.gradle.wrapper.GradleWrapperMain. Upstream script kept byte-for-byte; plan artifact metadata is stale. | open |  | 2026-12-03T22:42:24.507Z |  |

````json
[
  {
    "id": 1,
    "kind": "deviation",
    "phase": "01",
    "file": "gradlew",
    "line": null,
    "description": "PLAN 01-01 must_haves.artifacts requires the literal string GradleWrapperMain inside gradlew, but the SHA-256-pinned official Gradle 9.9.1 script bootstraps via -jar $APP_HOME/gradle/wrapper/gradle-wrapper.jar and the main class comes from the JAR manifest Main-Class: org.gradle.wrapper.GradleWrapperMain. Upstream script kept byte-for-byte; plan artifact metadata is stale.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-03T22:42:24.507Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  }
]
````
