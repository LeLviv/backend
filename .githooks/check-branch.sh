#!/usr/bin/env bash
set -euo pipefail

branch="${1:-$(git symbolic-ref --short HEAD 2>/dev/null || git rev-parse --abbrev-ref HEAD 2>/dev/null || true)}"

# Allow detached HEAD (e.g. during rebase or CI checkout) and main/develop
if [[ -z "$branch" || "$branch" == "HEAD" || "$branch" == "main" || "$branch" == "develop" ]]; then
    exit 0
fi

feature_pattern='^feature/[A-Z]+-[0-9]+-[a-z0-9-]+$'
release_pattern='^release/[A-Z]+-[0-9]+-v?[0-9]+\.[0-9]+\.[0-9]+(-[a-zA-Z0-9.-]+)?$'
hotfix_pattern='^hotfix/[A-Z]+-[0-9]+-[a-z0-9-]+$'

if [[ "$branch" =~ $feature_pattern || "$branch" =~ $release_pattern || "$branch" =~ $hotfix_pattern ]]; then
    exit 0
fi

cat >&2 <<EOF
ERROR: Invalid branch name '$branch'.
Guide: https://github.com/LeLviv/.github/wiki/Fixing-Naming-Errors#branch-name
EOF
exit 1
