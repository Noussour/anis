# 0004. Voice following behind a fallback

Status: accepted, 2026-12-24. Replaces the proposal of 2026-12-23, which kept the model out until 17 January 2027.

## Context

Two speech models know Warsh. Talqin is licensed under AGPL-3.0: a distributed app that contains it must be AGPL-3.0 as a whole. Abdou is MIT. On recordings, the MIT model with our own rules showed the right verse 96.5% of the time, and 92.1% in a simulated room. See [voice-following.md](../voice-following.md).

## Decision

1. Both apps contain the MIT model and sherpa-onnx. The AGPL model never enters them.
2. Voice is a choice of the person. Tapping is the default and always works, also while the voice is followed.
3. The model and the library are downloaded at build time and checked by their digest. They are not in the repository.
4. A public build still waits for tests on real phones and the opinion of a scholar.

## Consequences

- The iPhone and Android apps grow by the model (36 MB) and the library.
- The apps need no network, and the sound never leaves the phone.
