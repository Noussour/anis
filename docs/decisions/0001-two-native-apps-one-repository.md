# 0001. Two native apps in one repository

Status: accepted, 2026-12-23

## Context

The course requires a native Android app in Java with SQLite. The team also wants an iPhone app for Ramadan, with a microphone that listens for over an hour. Five people at most, no budget.

## Options

1. Java for Android, Swift and SwiftUI for iPhone, shared data and test cases
2. Java for Android, Flutter for iPhone
3. Java for Android, React Native for iPhone

## Decision

Option 1. A cross-platform tool saves work only when it replaces both apps, and the course forbids that. With an iPhone app alone, it would add a runtime, plugins for audio and compass, and still need Xcode. Swift reaches the audio session, the compass and the speech library directly.

Rules that both apps must share live in `shared/` as data and test cases, not as code.

## Consequences

- Each rule is written twice. The fixtures make a difference visible in seconds.
- One command file, one design source, one history.
