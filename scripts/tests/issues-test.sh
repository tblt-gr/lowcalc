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

command -v jq > /dev/null || {
    echo 'jq is required: the fake gh uses it to apply --jq' >&2
    exit 1
}

mkdir "$work/bin"
cat > "$work/bin/gh" <<'FAKE'
#!/bin/sh
# Behaves like gh on the calls the scripts make: state filters, 30 results by
# default, one page without --paginate, and --jq applied to each page.
# State lives in $FAKE_STATE: calls, {issues,labels,milestones}.json, bodies/.
set -eu
# One line per call, although a --jq expression may span several.
printf '%s' "$*" | tr '\n' ' ' >> "$FAKE_STATE/calls"
echo >> "$FAKE_STATE/calls"

command="$1 ${2:-}"
[ "$1" != api ] || command=api
shift
[ "$command" = api ] || shift

target='' expression=. method=GET paginate=false limit=30 title='' label='' milestone='' field=''
while [ "$#" -gt 0 ]; do
    case $1 in
        --paginate) paginate=true ;;
        --jq) expression=$2 && shift ;;
        --method) method=$2 && shift ;;
        --limit) limit=$2 && shift ;;
        --title) title=$2 && shift ;;
        --label) label=$2 && shift ;;
        --milestone) milestone=$2 && shift ;;
        -f) field=$2 && shift ;;
        --json | --color | --body-file) shift ;;
        -*) echo "fake gh: unexpected option: $1" >&2 && exit 1 ;;
        *) target=$1 ;;
    esac
    shift
done

holds() {
    jq -e --arg value "$2" "any(.[]; $3 == \$value)" "$FAKE_STATE/$1.json" > /dev/null
}

append() {
    file="$FAKE_STATE/$1.json"
    shift
    jq -c "$@" "$file" > "$file.new"
    mv "$file.new" "$file"
}

case $command in
    api)
        path=${target%%\?*}
        resource=${path##*/}
        query="&${target#"$path"}&"
        query=$(printf '%s' "$query" | tr '?' '&')
        state=open per_page=30
        case $query in *'&state='*) state=${query##*'&state='} && state=${state%%&*} ;; esac
        case $query in *'&per_page='*) per_page=${query##*'&per_page='} && per_page=${per_page%%&*} ;; esac
        if [ "$method" = POST ]; then
            ! holds "$resource" "${field#title=}" .title || { echo 'HTTP 422: already exists' >&2 && exit 1; }
            append "$resource" --arg title "${field#title=}" '. + [{title: $title, state: "open"}]'
            echo '{}'
            exit 0
        fi
        [ ! -f "$FAKE_STATE/fail-list" ] || exit 1
        jq -c --arg state "$state" '[.[] | select($state == "all" or .state == $state)]' \
            "$FAKE_STATE/$resource.json" > "$FAKE_STATE/selected"
        total=$(jq length "$FAKE_STATE/selected")
        offset=0
        while :; do
            jq -c ".[$offset:$((offset + per_page))]" "$FAKE_STATE/selected" | jq -r "$expression"
            offset=$((offset + per_page))
            "$paginate" && [ "$offset" -lt "$total" ] || break
        done
        ;;
    'label list') jq -c ".[:$limit]" "$FAKE_STATE/labels.json" | jq -r "$expression" ;;
    'label create')
        ! holds labels "$target" .name || { echo 'label already exists' >&2 && exit 1; }
        append labels --arg name "$target" '. + [{name: $name}]'
        ;;
    'issue create')
        holds labels "$label" .name || { echo "label not found: $label" >&2 && exit 1; }
        holds milestones "$milestone" .title || { echo "milestone not found: $milestone" >&2 && exit 1; }
        append issues --arg title "$title" --arg label "$label" \
            '. + [{number: (length + 1), title: $title, state: "open", state_reason: null, labels: [{name: $label}]}]'
        cat > "$FAKE_STATE/bodies/${title%% *}"
        ;;
    *)
        echo "fake gh: unexpected command: $command" >&2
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
    echo '[]' > "$FAKE_STATE/issues.json"
    echo '[]' > "$FAKE_STATE/labels.json"
    echo '[]' > "$FAKE_STATE/milestones.json"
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
    unexpected=$(grep -v -e '^label list ' \
        -e '^api repos/{owner}/{repo}/milestones?' \
        -e '^api repos/{owner}/{repo}/issues?' "$FAKE_STATE/calls" || true)
    expect 'writing calls' '' "$unexpected"
    expect 'writing api calls' 0 "$(count 'POST' "$FAKE_STATE/calls")"
}

# add <file> <jq filter> [jq arguments]: change one JSON file of the fake.
add() {
    file="$FAKE_STATE/$1.json"
    filter=$2
    shift 2
    jq -c "$@" "$filter" "$file" > "$file.new"
    mv "$file.new" "$file"
}

# add_issue <number> <title> [label] [state] [state_reason]
add_issue() {
    add issues '. + [{number: $number, title: $title, state: $state,
        state_reason: (if $reason == "" then null else $reason end),
        labels: (if $label == "" then [] else [{name: $label}] end)}]' \
        --argjson number "$1" --arg title "$2" --arg label "${3-area:sample}" \
        --arg state "${4-open}" --arg reason "${5-}"
}

add_pull_request() {
    add_issue "$@"
    add issues '.[-1].pull_request = {}'
}

# Enough unrelated issues to push what follows past the first page.
add_many_issues() {
    add issues '. + [range(1000; 1150) | {number: ., title: "Unrelated \(.)",
        state: "open", state_reason: null, labels: []}]'
}

created() { count '^issue create ' "$FAKE_STATE/calls"; }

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
    add_issue 7 'DOC-001 - Renamed since publication'
    output=$(publish 1)
    printf '%s\n' "$output" | grep -q '^already published: DOC-001 - Sample DOC-001 (#7)$'
    expect 'issues created' 9 "$(created)"
    [ ! -f "$FAKE_STATE/bodies/DOC-001" ]
}

closed_issue_is_not_created_again() {
    new_fixture
    add_issue 7 'DOC-001 - Sample DOC-001' area:sample closed completed
    publish 1
    expect 'issues created' 9 "$(created)"
}

issue_beyond_the_first_page_is_found() {
    new_fixture
    add_many_issues
    add_issue 7 'DOC-001 - Sample DOC-001'
    publish 1
    expect 'issues created' 9 "$(created)"
}

unlabelled_outsider_issue_does_not_block_publishing() {
    new_fixture
    add_issue 7 'DOC-001 - Opened by someone else' ''
    add_issue 8 'ARC-001 - Opened from a form' bug
    publish 1
    expect 'issues created' 10 "$(created)"
}

pull_request_is_not_a_published_ticket() {
    new_fixture
    add_pull_request 7 'DOC-001 - Sample DOC-001'
    publish 1
    expect 'issues created' 10 "$(created)"
}

title_must_start_with_the_ticket_code() {
    new_fixture
    add_issue 7 'Follow-up of DOC-001 - Sample'
    add_issue 8 'ARC-001, second part'
    publish 1
    expect 'issues created' 10 "$(created)"
}

existing_labels_and_milestone_are_reused() {
    new_fixture
    add labels '. + [range(150) | {name: "other \(.)"}] + [{name: "area:sample"}]'
    add milestones '. + [range(150) | {title: "old \(.)", state: "open"}]
        + [{title: "v0.1.0", state: "open"}]'
    publish 1
    expect 'labels or milestones created' 0 "$(count '^label create \|POST' "$FAKE_STATE/calls")"
}

closed_milestone_is_not_created_again() {
    new_fixture
    add milestones '. + [{title: "v0.1.0", state: "closed"}]'
    output=$(publish 1 --dry)
    expect 'milestones announced' 0 "$(printf '%s\n' "$output" | grep -c 'would create milestone' || true)"
}

publishing_twice_creates_nothing_the_second_time() {
    new_fixture
    publish 1
    expect 'issues created' 10 "$(created)"
    expect 'labels created' 1 "$(count '^label create area:sample' "$FAKE_STATE/calls")"
    expect 'milestones created' 1 "$(count 'POST' "$FAKE_STATE/calls")"
    : > "$FAKE_STATE/calls"
    publish 1
    only_read_calls
}

issues_are_created_in_order_with_title_label_and_milestone() {
    new_fixture
    publish 1
    expect 'creation order' "$(printf '%s ' $codes)" \
        "$(jq -r '.[].title | split(" ")[0]' "$FAKE_STATE/issues.json" | tr '\n' ' ')"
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
    expect 'listing attempted' 1 "$(count '/issues?' "$FAKE_STATE/calls")"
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
    add_issue 1 'UI-001 - Sample UI-001' area:sample closed not_planned
    add_issue 2 'ARC-001 - Sample ARC-001' area:sample open reopened
    add_issue 3 'DAT-001 - Opened by someone else' '' closed completed
    add_issue 4 'Revert DOC-001 - Sample' area:sample closed completed
    add_many_issues
    add_issue 5 'DOM-001 - Sample DOM-001' area:sample closed completed
    cp -R "$sprint" "$fixture/before"
    output=$(sync_roadmap)
    expect 'output' 'marked done: DOM-001 (#5)' "$output"
    grep -q '^- \[x\] \[DOM-001\]' "$sprint/ROADMAP.md"
    expect 'checked boxes' 1 "$(count '^- \[x\]' "$sprint/ROADMAP.md")"
    expect 'open boxes' 9 "$(count '^- \[ \]' "$sprint/ROADMAP.md")"
    expect 'frontmatter status' 'status: done' "$(sed -n '8p' "$sprint/DOM-001-sample.md")"
    expect 'body status' 1 "$(count '^status: this line belongs to the body.$' "$sprint/DOM-001-sample.md")"
    for code in $codes; do
        [ "$code" = DOM-001 ] || cmp "$fixture/before/$code-sample.md" "$sprint/$code-sample.md"
    done
}

missing_roadmap_line_changes_nothing() {
    new_fixture
    add_issue 1 'ARC-001 - Sample ARC-001' area:sample closed completed
    add_issue 2 'DOM-001 - Sample DOM-001' area:sample closed completed
    sed '/\[DOM-001\]/d' "$sprint/ROADMAP.md" > "$fixture/roadmap"
    cp "$fixture/roadmap" "$sprint/ROADMAP.md"
    cp -R "$sprint" "$fixture/before"
    if sync_roadmap 2> "$fixture/errors"; then return 1; fi
    grep -q 'ROADMAP.md: no line for DOM-001' "$fixture/errors"
    diff -r "$fixture/before" "$sprint"
}

roadmap_dry_run_changes_no_file() {
    new_fixture
    add_issue 5 'DOM-001 - Sample DOM-001' area:sample closed completed
    cp -R "$sprint" "$fixture/before"
    sync_roadmap --dry | grep -q '^would mark done: DOM-001 (#5)$'
    diff -r "$fixture/before" "$sprint"
    only_read_calls
}

issue_forms_set_no_area_label() {
    # A form label is applied for anyone, which would defeat the area: rule.
    expect 'area labels in forms' '' "$(grep -rn 'area:' "$repo/.github/ISSUE_TEMPLATE" || true)"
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
run closed_issue_is_not_created_again
run issue_beyond_the_first_page_is_found
run unlabelled_outsider_issue_does_not_block_publishing
run pull_request_is_not_a_published_ticket
run title_must_start_with_the_ticket_code
run existing_labels_and_milestone_are_reused
run closed_milestone_is_not_created_again
run publishing_twice_creates_nothing_the_second_time
run issues_are_created_in_order_with_title_label_and_milestone
run body_has_no_frontmatter
run invalid_ticket_stops_before_any_write
run failed_issue_listing_creates_nothing
run bad_arguments_are_refused
run roadmap_marks_only_the_completed_ticket
run missing_roadmap_line_changes_nothing
run roadmap_dry_run_changes_no_file
run issue_forms_set_no_area_label
run versioned_sprint_1_has_ten_publishable_tickets

printf '%s passed, %s failed\n' "$passed" "$failed"
[ "$failed" -eq 0 ]
