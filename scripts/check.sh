#!/bin/sh
# Every check, the same locally and in CI: the scripts in scripts/checks/, their
# tests and those of the other scripts, then Spotless and Gradle's checks.
#
# Usage: sh scripts/check.sh
#
# Every failing script is reported before stopping. commit-message.sh is left to
# the commit-msg hook, as it needs a message.
set -eu

CDPATH='' cd -- "$(dirname -- "$0")/.."

failed=''
for script in scripts/checks/*.sh scripts/tests/*.sh; do
    [ "$script" != scripts/checks/commit-message.sh ] || continue
    echo "== $script"
    sh "$script" || failed="$failed $script"
done
if [ -n "$failed" ]; then
    echo "failed:$failed" >&2
    exit 1
fi

echo '== ./gradlew spotlessCheck check'
./gradlew spotlessCheck check
