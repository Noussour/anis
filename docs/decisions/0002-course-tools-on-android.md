# 0002. Course tools on Android, not the modern defaults

Status: accepted, 2026-12-23

## Context

Google recommends Kotlin, Compose, Room and one activity. The teacher grades Java, XML views, several activities, `ListView` with a custom adapter, and `SQLiteOpenHelper`.

## Decision

Use the course's tools everywhere. Keep from Google's advice what does not conflict: separate layers, a repository per entity, work off the main thread, edge-to-edge screens, current target version.

## Consequences

- The code can be explained line by line in the oral demo.
- More code for lists and threads. Shared examples exist: `PlanActivity`, `NightAdapter`, `App.background()`.
- An AI agent will tend to propose Compose or Room. `AGENTS.md` forbids it.
