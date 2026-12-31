#!/bin/sh
# Tests for scripts/ci/gate.sh: every job, result and event.
set -eu

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
shell=${SHELL_UNDER_TEST:-sh}
jobs='pr-title check tests build secrets dependencies'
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
both='{"pr-title":{"result":"skipped"},"check":{"result":"success"},"tests":{"result":"success"},
"build":{"result":"success"},"secrets":{"result":"success"},"dependencies":{"result":"skipped"}}'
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

# "CI gate" must need every job of the workflow, or a job added later would not
# count. The submission is left out: it runs after the merge.

# ungated <workflow>: the job ids that differ from the "needs" of ci-gate.
ungated() {
    awk '
        /^[^ #]/ { jobs = /^jobs:/ }
        jobs && /^  [A-Za-z0-9_-]+:/ {
            id = $0; sub(/^  /, "", id); sub(/:.*/, "", id)
            if (id != "ci-gate" && id != "dependency-submission") all[id] = 1
        }
        jobs && id == "ci-gate" && /^    needs: \[.*\]$/ {
            list = $0; sub(/^[^[]*\[/, "", list); sub(/\]$/, "", list)
            count = split(list, names, /, */)
            for (i = 1; i <= count; i++) needed[names[i]] = 1
        }
        END {
            for (job in all) if (!(job in needed)) print job
            for (job in needed) if (!(job in all)) print job
        }
    ' "$1"
}

workflow=$repo/.github/workflows/ci.yml
gap=$(ungated "$workflow")
[ -z "$gap" ] || {
    failed=$((failed + 1))
    printf 'FAIL ci-gate "needs" differs from the jobs of ci.yml: %s\n' "$gap"
}

# The comparison itself sees a job added to the workflow.
added=$(mktemp)
trap 'rm -f "$added"' EXIT
{
    cat "$workflow"
    printf '\n  added-later:\n    runs-on: ubuntu-26.04\n'
} > "$added"
[ "$(ungated "$added")" = added-later ] || {
    failed=$((failed + 1))
    echo 'FAIL a job added to ci.yml should be reported'
}

[ "$failed" -eq 0 ] || {
    echo "$failed test(s) failed" >&2
    exit 1
}
