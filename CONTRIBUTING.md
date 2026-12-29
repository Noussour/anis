# Contributing

## First time

You need Git, Python 3.10, and Docker (Docker Desktop or OrbStack). For the iPhone app you also need a Mac with Xcode 27.

```bash
make setup
```

```bash
make dev
```

`make setup` also installs a git hook that stops a commit holding a recording. If you had already run it, run `make hooks` once.

`make` alone lists every command. The first Android build downloads about 3 GB, later builds use a cache.

**On Windows,** work inside WSL 2: `make`, the scripts and the linked folders expect it.

## Work

1. Take the next step of [docs/implementation-plan.md](docs/implementation-plan.md) and tell the others.
2. Pull `main`. We work on it directly, without branches.
3. Read the guide of the folder you will change: [android](docs/android.md) or [ios](docs/ios.md).
4. Keep the change small enough to read in 20 minutes.
5. Run `make format`, `make lint`, `make check` and `make test`.
6. Commit and push to `main`. If CI fails, fix it before anything else.

## Commits

[Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/): `type(scope): what changes`. One line, no body, no co-author, no mention of an AI tool.

- Types: `feat`, `fix`, `docs`, `test`, `refactor`, `build`, `ci`, `chore`
- Scopes: `android`, `ios`, `shared`, `design`

## Working with an AI agent

[AGENTS.md](AGENTS.md) gives agents the rules. Claude Code reads it through `CLAUDE.md`. Skills are in `.agents/skills`, linked from `.claude/skills`.

- Start one session per step of the plan: "Do step A1 of the implementation plan".
- You are responsible for the code. Read it, run it, and be able to explain it in the oral demo.
- An agent never writes Quran text or a ruling. If it did, delete it.
- To correct an agent twice for the same thing, add one line to `AGENTS.md`.

## Religious content

Any change to the text, the prayer mode, the prayer times or their wording follows [docs/religious-content.md](docs/religious-content.md), even a comma.
