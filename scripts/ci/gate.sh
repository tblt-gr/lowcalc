#!/bin/sh
# The verdict of the "CI gate" job of .github/workflows/ci.yml.
#
# Usage: NEEDS='<toJSON(needs)>' EVENT=<event name> sh scripts/ci/gate.sh
#
# Every job must have succeeded. Only outside pull requests may pr-title and
# dependencies be skipped, as they run on pull requests alone.
set -eu
: "${NEEDS:?}" "${EVENT:?}"

# One "job result" line for each job expected or listed in NEEDS.
results=$(printf '%s' "$NEEDS" | jq -r '
    . as $needs
    | (keys + ["pr-title", "check", "tests", "build", "secrets", "dependencies"] | unique)[]
    | "\(.) \($needs[.].result // "missing")"
')

failed=0
while read -r job result; do
    echo "$job: $result"
    case $job:$result in
        *:success) ;;
        pr-title:skipped | dependencies:skipped) [ "$EVENT" != pull_request ] || failed=1 ;;
        *) failed=1 ;;
    esac
done << EOF
$results
EOF
exit "$failed"
