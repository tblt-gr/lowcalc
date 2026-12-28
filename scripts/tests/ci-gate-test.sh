#!/bin/sh
# Tests for scripts/ci/gate.sh: every job, result and event.
set -eu

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
shell=${SHELL_UNDER_TEST:-sh}
jobs='pr-title check build secrets dependencies'
failed=0

# needs <job> <result>: every required job succeeded, except that one. The
# result "missing" removes it.
needs() {
    json=''
    for name in $jobs; do
        result=success
        [ "$name" != "$1" ] || result=$2
        [ "$result" = missing ] || json="$json${json:+,}\"$name\":{\"result\":\"$result\",\"outputs\":{}}"
    done
    printf '{%s}' "$json"
}

# gate <pass|fail> <event> <needs JSON>
gate() {
    status=0
    output=$(NEEDS=$3 EVENT=$2 "$shell" "$repo/scripts/ci/gate.sh" 2>&1) || status=$?
    verdict=fail
    [ "$status" -ne 0 ] || verdict=pass
    [ "$verdict" = "$1" ] && return
    failed=$((failed + 1))
    printf 'FAIL gate should %s on %s with %s: status %s\n' "$1" "$2" "$3" "$status"
    printf '%s\n' "$output" | sed 's/^/     /'
}

for event in pull_request push; do
    for job in $jobs; do
        gate pass "$event" "$(needs "$job" success)"
        for result in failure cancelled missing ''; do
            gate fail "$event" "$(needs "$job" "$result")"
        done
        case $event:$job in
            push:pr-title | push:dependencies) gate pass "$event" "$(needs "$job" skipped)" ;;
            *) gate fail "$event" "$(needs "$job" skipped)" ;;
        esac
    done
done

# A push to main skips both pull request jobs at once.
both='{"pr-title":{"result":"skipped"},"check":{"result":"success"},"build":{"result":"success"},
"secrets":{"result":"success"},"dependencies":{"result":"skipped"}}'
gate pass push "$both"
gate fail pull_request "$both"

# A job added to "needs" but unknown here is judged too.
extra=$(needs check success)
gate pass push "${extra%\}},\"extra\":{\"result\":\"success\"}}"
gate fail push "${extra%\}},\"extra\":{\"result\":\"failure\"}}"
gate fail push "${extra%\}},\"extra\":{\"result\":\"skipped\"}}"

# Nothing to judge is never a success.
gate fail push ''
gate fail push '{}'
gate fail push 'not json'
gate fail '' "$(needs check success)"

[ "$failed" -eq 0 ] || {
    echo "$failed test(s) failed" >&2
    exit 1
}
