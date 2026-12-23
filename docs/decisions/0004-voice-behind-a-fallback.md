# 0004. Voice following comes last, behind a fallback

Status: proposed, 2026-12-23. Decide on 17 January 2027.

## Context

The best Warsh model found was published on 15 December 2026, tested by its author only, and licensed under AGPL-3.0. A distributed app that contains it must be licensed as a whole under AGPL-3.0, with its source. No measurement exists for prayer at 1 to 2 metres.

## Decision

1. Build tapping, then voice-gated scrolling. Both work in every riwaya and need no Quran model.
2. Test the model on our own recordings with the limits of [voice-following.md](../voice-following.md).
3. Add it only if it passes **and** the whole team, the teacher and a scholar agree.

Keep the model and its library out of the repository until then.

## Consequences

- The Ramadan version does not depend on the model.
- If the model passes, the project's licence must be AGPL-3.0 before anyone outside the team receives a build.
- If AGPL is refused, the MIT model stays as a second option, with lower expectations.
