#!/bin/sh
# Tests for scripts/issues/*.sh. A fake gh at the front of PATH records every
# call, so nothing here ever reaches GitHub.
set -eu

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
trap 'exit 1' INT TERM
shell=${SHELL_UNDER_TEST:-sh}
passed=0
failed=0

codes='DOC-001 ARC-001 QLT-001 QLT-002 UI-001 UI-002 DOM-001 DAT-001 UI-003 QLT-003'

mkdir "$work/bin"
cat > "$work/bin/gh" <<'FAKE'
#!/bin/sh
# State lives in $FAKE_STATE: calls, issues ("state_reason<tab>title"), labels,
# milestones, bodies/.
set -eu
printf '%s\n' "$*" >> "$FAKE_STATE/calls"

value_of() {
    option=$1
    shift
    while [ "$#" -gt 1 ]; do
        if [ "$1" = "$option" ]; then
            printf '%s\n' "$2"
            return 0
        fi
        shift
    done
}

case "$1 ${2:-}" in
    'issue list')
        [ ! -f "$FAKE_STATE/fail-list" ] || exit 1
        # The installed gh has no stateReason field here: refuse it like gh does.
        case "$*" in
            *stateReason*) echo 'Unknown JSON field: "stateReason"' >&2 && exit 1 ;;
        esac
        cut -f 2 "$FAKE_STATE/issues"
        ;;
    'issue create')
        title=$(value_of --title "$@")
        printf 'open\t%s\n' "$title" >> "$FAKE_STATE/issues"
        cat > "$FAKE_STATE/bodies/${title%% *}"
        ;;
    'label list') cat "$FAKE_STATE/labels" ;;
    'label create') printf '%s\n' "$3" >> "$FAKE_STATE/labels" ;;
    'api '*)
        case "$*" in
            *'/issues?state=closed'*) grep -v '^open' "$FAKE_STATE/issues" || true ;;
            *'--method POST'*)
                for argument in "$@"; do
                    case $argument in
                        title=*) printf '%s\n' "${argument#title=}" >> "$FAKE_STATE/milestones" ;;
                    esac
                done
                ;;
            *) cat "$FAKE_STATE/milestones" ;;
        esac
        ;;
    *)
        echo "fake gh: unexpected call: $*" >&2
        exit 1
        ;;
esac
FAKE
chmod +x "$work/bin/gh"
PATH="$work/bin:$PATH"
GH_CONFIG_DIR="$work/no-gh-config"
export PATH GH_CONFIG_DIR

# A throwaway repository with the scripts and ten small tickets.
new_fixture() {
    fixture=$(mktemp -d "$work/fixture.XXXXXX")
    FAKE_STATE="$fixture/state"
    export FAKE_STATE
    sprint="$fixture/docs/specs/issues/sprint1"
    mkdir -p "$FAKE_STATE/bodies" "$sprint" "$fixture/scripts"
    : > "$FAKE_STATE/calls"
    : > "$FAKE_STATE/issues"
    : > "$FAKE_STATE/labels"
    : > "$FAKE_STATE/milestones"
    cp -R "$repo/scripts/issues" "$fixture/scripts/issues" 2>/dev/null || true
    printf '# Roadmap\n\n' > "$sprint/ROADMAP.md"
    printf '# Sprint 1\n' > "$sprint/README.md"
    order=0
    for code in $codes; do
        order=$((order + 1))
        cat > "$sprint/$code-sample.md" <<TICKET
---
id: $code
title: Sample $code
sprint: 1
release: v0.1.0
order: $order
area: sample
status: todo
depends_on: []
---

## Problem and scope

Body of $code.

---

status: this line belongs to the body.
TICKET
        printf -- '- [ ] [%s](%s-sample.md) Sample %s\n' "$code" "$code" "$code" >> "$sprint/ROADMAP.md"
    done
}

publish() { "$shell" "$fixture/scripts/issues/publish-sprint.sh" "$@"; }
sync_roadmap() { "$shell" "$fixture/scripts/issues/sync-roadmap.sh" "$@"; }

count() { grep -c -- "$1" "$2" || true; }

expect() {
    # expect <description> <expected> <actual>
    if [ "$2" != "$3" ]; then
        printf '  %s: expected "%s", got "%s"\n' "$1" "$2" "$3" >&2
        return 1
    fi
}

run() {
    # Each test runs in a subshell where the first failing command stops it.
    set +e
    (set -e; "$1") > "$work/log" 2>&1
    result=$?
    set -e
    if [ "$result" -eq 0 ]; then
        passed=$((passed + 1))
        printf 'ok   %s\n' "$1"
    else
        failed=$((failed + 1))
        printf 'FAIL %s\n' "$1"
        sed 's/^/     /' "$work/log"
    fi
}

only_read_calls() {
    unexpected=$(grep -v -e '^issue list ' -e '^label list ' \
        -e '^api repos/{owner}/{repo}/milestones?' \
        -e '^api repos/{owner}/{repo}/issues?' "$FAKE_STATE/calls" || true)
    expect 'writing calls' '' "$unexpected"
    expect 'writing api calls' 0 "$(count 'POST' "$FAKE_STATE/calls")"
}

dry_run_lists_ten_titles_and_writes_nothing() {
    new_fixture
    output=$(publish 1 --dry)
    for code in $codes; do
        printf '%s\n' "$output" | grep -q "$code - Sample $code"
    done
    expect 'titles listed' 10 "$(printf '%s\n' "$output" | grep -c ' - Sample ')"
    only_read_calls
}

existing_issue_is_not_created_again() {
    new_fixture
    printf 'open\tDOC-001 - Renamed since publication\n' > "$FAKE_STATE/issues"
    publish 1
    expect 'issues created' 9 "$(count '^issue create ' "$FAKE_STATE/calls")"
    [ ! -f "$FAKE_STATE/bodies/DOC-001" ]
}

publishing_twice_creates_nothing_the_second_time() {
    new_fixture
    publish 1
    expect 'issues created' 10 "$(count '^issue create ' "$FAKE_STATE/calls")"
    expect 'labels created' 1 "$(count '^label create area:sample' "$FAKE_STATE/calls")"
    expect 'milestones created' 1 "$(count 'POST' "$FAKE_STATE/calls")"
    : > "$FAKE_STATE/calls"
    publish 1
    only_read_calls
}

issues_are_created_in_order_with_title_label_and_milestone() {
    new_fixture
    publish 1
    expect 'creation order' "$(printf '%s ' $codes)" "$(cut -f 2 "$FAKE_STATE/issues" | cut -d ' ' -f 1 | tr '\n' ' ')"
    grep -q '^issue create --title DOM-001 - Sample DOM-001 --label area:sample --milestone v0.1.0 ' "$FAKE_STATE/calls"
}

body_has_no_frontmatter() {
    new_fixture
    publish 1
    body="$FAKE_STATE/bodies/DOC-001"
    expect 'first line' '## Problem and scope' "$(head -n 1 "$body")"
    expect 'id lines' 0 "$(count '^id: ' "$body")"
    expect 'depends_on lines' 0 "$(count '^depends_on:' "$body")"
    grep -q '^status: this line belongs to the body.$' "$body"
}

invalid_ticket_stops_before_any_write() {
    new_fixture
    sed '/^release:/d' "$sprint/UI-003-sample.md" > "$fixture/broken"
    cp "$fixture/broken" "$sprint/UI-003-sample.md"
    if publish 1 2> "$fixture/errors"; then return 1; fi
    grep -q "UI-003-sample.md: missing field 'release'" "$fixture/errors"
    expect 'calls' '' "$(cat "$FAKE_STATE/calls")"
}

failed_issue_listing_creates_nothing() {
    new_fixture
    : > "$FAKE_STATE/fail-list"
    if publish 1; then return 1; fi
    expect 'listing attempted' 1 "$(count '^issue list ' "$FAKE_STATE/calls")"
    only_read_calls
}

refused() {
    # refused <command>...: the script exits with status 2 and says why.
    status=0
    "$@" 2> "$fixture/errors" || status=$?
    expect "status of $*" 2 "$status"
    grep -q -e '^usage: ' -e '^no tickets: ' "$fixture/errors"
}

bad_arguments_are_refused() {
    new_fixture
    refused publish
    refused publish 1 --dry-run
    refused publish ../1
    refused publish 9
    refused sync_roadmap --force
    expect 'calls' '' "$(cat "$FAKE_STATE/calls")"
}

roadmap_marks_only_the_completed_ticket() {
    new_fixture
    printf 'completed\tDOM-001 - Sample DOM-001\nnot_planned\tUI-001 - Sample UI-001\nopen\tARC-001 - Sample ARC-001\n' > "$FAKE_STATE/issues"
    cp -R "$sprint" "$fixture/before"
    sync_roadmap
    grep -q '^- \[x\] \[DOM-001\]' "$sprint/ROADMAP.md"
    expect 'checked boxes' 1 "$(count '^- \[x\]' "$sprint/ROADMAP.md")"
    expect 'open boxes' 9 "$(count '^- \[ \]' "$sprint/ROADMAP.md")"
    expect 'frontmatter status' 'status: done' "$(sed -n '8p' "$sprint/DOM-001-sample.md")"
    expect 'body status' 1 "$(count '^status: this line belongs to the body.$' "$sprint/DOM-001-sample.md")"
    for code in $codes; do
        [ "$code" = DOM-001 ] || cmp "$fixture/before/$code-sample.md" "$sprint/$code-sample.md"
    done
}

roadmap_dry_run_changes_no_file() {
    new_fixture
    printf 'completed\tDOM-001 - Sample DOM-001\n' > "$FAKE_STATE/issues"
    cp -R "$sprint" "$fixture/before"
    sync_roadmap --dry | grep -q 'DOM-001'
    diff -r "$fixture/before" "$sprint"
    only_read_calls
}

versioned_sprint_1_has_ten_publishable_tickets() {
    new_fixture
    rm -rf "$sprint"
    cp -R "$repo/docs/specs/issues/sprint1" "$sprint"
    output=$(publish 1 --dry)
    expect 'tickets' 10 "$(printf '%s\n' "$output" | grep -c '^would create: ')"
    for code in $codes; do
        printf '%s\n' "$output" | grep -q "^would create: $code - "
        grep -q "\[$code\]" "$sprint/ROADMAP.md"
    done
}

expect 'gh used by the tests' "$work/bin/gh" "$(command -v gh)"

run dry_run_lists_ten_titles_and_writes_nothing
run existing_issue_is_not_created_again
run publishing_twice_creates_nothing_the_second_time
run issues_are_created_in_order_with_title_label_and_milestone
run body_has_no_frontmatter
run invalid_ticket_stops_before_any_write
run failed_issue_listing_creates_nothing
run bad_arguments_are_refused
run roadmap_marks_only_the_completed_ticket
run roadmap_dry_run_changes_no_file
run versioned_sprint_1_has_ten_publishable_tickets

printf '%s passed, %s failed\n' "$passed" "$failed"
[ "$failed" -eq 0 ]
