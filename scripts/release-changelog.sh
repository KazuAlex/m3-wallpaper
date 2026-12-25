#!/usr/bin/env bash
# Moves the unreleased changes under a version, in the changelog: release-changelog.sh 1.2.3
# Without unreleased changes, or when the version is already there, nothing changes.
set -euo pipefail

version=$1
cd "$(dirname "$0")/.."

if ! grep -q "^## ${version//./\\.} - " CHANGELOG.md &&
    sed -n '/^## Unreleased$/,/^## [0-9]/p' CHANGELOG.md | grep '^- ' > /dev/null; then
    sed -i "s/^## Unreleased$/## Unreleased\n\n## $version - $(date -u +%F)/" CHANGELOG.md
fi
