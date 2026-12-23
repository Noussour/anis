# 0003. The Quran text and font stay outside git

Status: accepted, 2026-12-23. Review when the King Fahd Complex answers.

## Context

The apps need the Warsh text and its font. Copies of the Complex's licence contradict each other on redistribution, and the public copy we use has no licence file.

## Options

1. Commit the files
2. Download them from a pinned commit, check them by SHA-256, build the database locally
3. Generate or type the text. Rejected at once: no error is acceptable

## Decision

Option 2. `make quran` does it once. The manifest in git records the source, the hashes and a digest of the whole text. Both apps check the digest before showing a verse.

## Consequences

- A new clone needs the internet once.
- Nobody can change a letter without a failing check.
- The built apps contain the text, so they stay private until the licence is clear.
