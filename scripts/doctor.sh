#!/usr/bin/env bash
# Check the tools that `make` needs, and say how to get a missing one.
set -uo pipefail
missing=0

need() { # name, how to get it, command that must succeed
  local name=$1 fix=$2
  shift 2
  if "$@" > /dev/null 2>&1; then
    echo "  ok       $name"
  else
    echo "  missing  $name: $fix"
    missing=1
  fi
}

echo "Shared"
need "Python 3.10 or later" "install it from python.org" python3 -c 'import sys; sys.exit(sys.version_info < (3, 10))'
need "curl" "install curl" curl --version
need "ffmpeg" "run: brew install ffmpeg, or apt-get install ffmpeg" ffmpeg -version

echo "Android"
need "Docker with Compose" "install Docker Desktop or OrbStack, then start it" docker compose version
need "Docker is running" "start Docker" docker info

if [ "$(uname)" = Darwin ]; then
  echo "iPhone"
  need "Xcode 27 or later" "install it from the App Store" bash -c '[ "$(xcodebuild -version | sed -n "s/^Xcode \([0-9]*\).*/\1/p")" -ge 27 ]'
  need "iOS Simulator runtime" "run: xcodebuild -downloadPlatform iOS" bash -c 'xcrun simctl list runtimes | grep -q "^iOS"'
else
  echo "iPhone"
  echo "  skipped  Xcode runs on macOS only"
fi

echo "Optional"
need "Node 22 (only for make png and agent skills)" "install it from nodejs.org" node --version
exit $missing
