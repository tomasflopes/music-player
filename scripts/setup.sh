#!/bin/sh
# One-time setup after cloning: enables the git hooks, then reports what is missing.
# usage: scripts/setup.sh
set -e
cd "$(dirname "$0")/.."
chmod +x .githooks/* scripts/*.sh gradlew
git config core.hooksPath .githooks
echo "git hooks enabled (.githooks/pre-push runs ./gradlew check)"
exec scripts/check-env.sh
