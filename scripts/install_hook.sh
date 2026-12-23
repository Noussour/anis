#!/usr/bin/env bash
# Install a git hook that stops a commit holding a recording. It never replaces a hook that is already there.
#
# It is a `commit-msg` hook because some computers set `core.hooksPath` to a folder that calls only this one.
set -euo pipefail
hooks=$(git rev-parse --path-format=absolute --git-common-dir)/hooks
hook=$hooks/commit-msg
mark='# Anis: no recording in git'

if [ -e "$hook" ] && ! grep -qF "$mark" "$hook"; then
  echo "A commit-msg hook is already there, so nothing changed. Add this line to $hook:"
  echo "  python3 scripts/check_recordings.py || exit 1"
  exit 0
fi
mkdir -p "$hooks"
cat > "$hook" << HOOK
#!/bin/sh
$mark
[ ! -f scripts/check_recordings.py ] || exec python3 scripts/check_recordings.py
HOOK
chmod +x "$hook"
used=$(git config core.hooksPath || true)
echo "Installed $hook"
[ -z "$used" ] || echo "git reads $used first: check that its commit-msg calls the one of the repository."
