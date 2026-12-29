#!/bin/sh
# Tests for scripts/issues/publish-sprint.sh. A fake gh at the front of PATH records every
# call, so nothing here ever reaches GitHub.
set -eu

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
trap 'exit 1' INT TERM
shell=${SHELL_UNDER_TEST:-sh}
passed=0
failed=0

codes='DOC-001 ARC-001 QLT-001 QLT-002 UI-001 DOM-001 UI-002 DAT-001 UI-003 QLT-003'

command -v jq > /dev/null || {
    echo 'jq is required: the fake gh uses it to apply --jq' >&2
    exit 1
}

mkdir "$work/bin"
cat > "$work/bin/gh" <<'FAKE'
#!/bin/sh
# Behaves like gh on the calls the script makes: state filters, 30 results by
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

# holds <file> <value> <jq expression on one item>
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
        holds milestones "$milestone" 'select(.state == "open").title' ||
            { echo "milestone not found: $milestone" >&2 && exit 1; }
        append issues --arg title "$title" --arg label "$label" \
            '. + [{number: (length + 1), title: $title, state: "open", labels: [{name: $label}]}]'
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

# A throwaway repository with the script and ten small tickets.
new_fixture() {
    fixture=$(mktemp -d "$work/fixture.XXXXXX")
    FAKE_STATE="$fixture/state"
    export FAKE_STATE
    sprint="$fixture/docs/specs/issues/sprint1"
    mkdir -p "$FAKE_STATE/bodies" "$sprint" "$fixture/scripts"
    : > "$FAKE_STATE/calls"
    for name in issues labels milestones; do
        echo '[]' > "$FAKE_STATE/$name.json"
    done
    cp -R "$repo/scripts/issues" "$fixture/scripts/issues"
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
depends_on: []
---

## Problem and scope

Body of $code.

---

area: this line belongs to the body.
TICKET
    done
}

publish() { "$shell" "$fixture/scripts/issues/publish-sprint.sh" "$@"; }

count() { grep -c -- "$1" "$2" || true; }

created() { count '^issue create ' "$FAKE_STATE/calls"; }

expect() {
    # expect <description> <expected> <actual>
    if [ "$2" != "$3" ]; then
        printf '  %s: expected "%s", got "%s"\n' "$1" "$2" "$3" >&2
        return 1
    fi
}

only_read_calls() {
    unexpected=$(grep -v -e '^label list ' \
        -e '^api repos/{owner}/{repo}/milestones?' \
        -e '^api repos/{owner}/{repo}/issues?' "$FAKE_STATE/calls" || true)
    expect 'writing calls' '' "$unexpected"
}

# add <file> <jq filter> [jq arguments]: change one JSON file of the fake.
add() {
    file="$FAKE_STATE/$1.json"
    filter=$2
    shift 2
    jq -c "$@" "$filter" "$file" > "$file.new"
    mv "$file.new" "$file"
}

# add_issue <number> <title> [label] [state]
add_issue() {
    add issues '. + [{number: $number, title: $title, state: $state,
        labels: (if $label == "" then [] else [{name: $label}] end)}]' \
        --argjson number "$1" --arg title "$2" --arg label "${3-area:sample}" \
        --arg state "${4-open}"
}

published_tickets_are_not_created_again() {
    new_fixture
    add_issue 7 'DOC-001 - Renamed since publication'
    # Push the next one past the first page, and close it.
    add issues '. + [range(1000; 1150) | {number: ., title: "Unrelated", state: "open", labels: []}]'
    add_issue 8 'ARC-001 - Sample ARC-001' area:sample closed
    output=$(publish 1)
    printf '%s\n' "$output" | grep -q '^already published: DOC-001 - Sample DOC-001 (#7)$'
    printf '%s\n' "$output" | grep -q '^already published: ARC-001 - Sample ARC-001 (#8)$'
    expect 'issues created' 8 "$(created)"
}

other_issues_do_not_block_publishing() {
    new_fixture
    add_issue 1 'DOC-001 - Opened by someone else' ''
    add_issue 2 'ARC-001 - Opened from a form' bug
    add_issue 3 'QLT-001 - A pull request'
    add issues '.[-1].pull_request = {}'
    add_issue 4 'Follow-up of UI-001 - Sample'
    add_issue 5 'UI-002, second part'
    publish 1
    expect 'issues created' 10 "$(created)"
}

publishing_twice_creates_nothing_the_second_time() {
    new_fixture
    publish 1
    expect 'issues created' 10 "$(created)"
    expect 'creation order' "$(printf '%s ' $codes)" \
        "$(jq -r '.[].title | split(" ")[0]' "$FAKE_STATE/issues.json" | tr '\n' ' ')"
    grep -q '^issue create --title DOM-001 - Sample DOM-001 --label area:sample --milestone v0.1.0 ' "$FAKE_STATE/calls"
    expect 'labels created' 1 "$(count '^label create area:sample' "$FAKE_STATE/calls")"
    expect 'milestones created' 1 "$(count 'POST' "$FAKE_STATE/calls")"
    : > "$FAKE_STATE/calls"
    publish 1
    only_read_calls
}

existing_labels_and_milestone_are_reused() {
    new_fixture
    add labels '. + [range(150) | {name: "other \(.)"}] + [{name: "area:sample"}]'
    add milestones '. + [range(150) | {title: "old \(.)", state: "open"}]
        + [{title: "v0.1.0", state: "open"}]'
    publish 1
    expect 'labels or milestones created' 0 "$(count '^label create \|POST' "$FAKE_STATE/calls")"
}

closed_milestone_stops_before_any_write() {
    new_fixture
    add milestones '. + [{title: "v0.1.0", state: "closed"}]'
    if publish 1 2> "$fixture/errors"; then return 1; fi
    grep -q '^milestone v0.1.0 is closed' "$fixture/errors"
    only_read_calls
    # Nothing left to publish: a closed milestone is no longer a problem.
    order=0
    for code in $codes; do
        order=$((order + 1))
        add_issue "$order" "$code - Sample $code" area:sample closed
    done
    publish 1
}

closed_milestone_stops_when_only_the_last_ticket_is_left() {
    new_fixture
    add milestones '. + [{title: "v0.1.0", state: "closed"}]'
    order=0
    for code in $codes; do
        order=$((order + 1))
        [ "$code" = QLT-003 ] || add_issue "$order" "$code - Sample $code" area:sample closed
    done
    if publish 1 2> "$fixture/errors"; then return 1; fi
    grep -q '^milestone v0.1.0 is closed' "$fixture/errors"
    only_read_calls
}

body_has_no_frontmatter() {
    new_fixture
    publish 1
    body="$FAKE_STATE/bodies/DOC-001"
    expect 'first line' '## Problem and scope' "$(head -n 1 "$body")"
    expect 'id lines' 0 "$(count '^id: ' "$body")"
    expect 'depends_on lines' 0 "$(count '^depends_on:' "$body")"
    grep -q '^area: this line belongs to the body.$' "$body"
}

# rejects <message> <sed script>: break one ticket; nothing is sent to GitHub.
rejects() {
    new_fixture
    sed "$2" "$sprint/UI-003-sample.md" > "$fixture/broken"
    cp "$fixture/broken" "$sprint/UI-003-sample.md"
    if publish 1 2> "$fixture/errors"; then return 1; fi
    grep -q -- "$1" "$fixture/errors"
    expect 'calls' '' "$(cat "$FAKE_STATE/calls")"
}

invalid_tickets_stop_before_any_call() {
    rejects "missing field 'release'" '/^release:/d'
    rejects "field 'sprint' is not 1" 's/^sprint: 1$/sprint: 2/'
    rejects "field 'order' is not a number" 's/^order: .*/order: first/'
    rejects 'empty body' '/^## /,$d'
    rejects 'duplicate ticket id: DOC-001' 's/^id: .*/id: DOC-001/'
}

failed_issue_listing_creates_nothing() {
    new_fixture
    : > "$FAKE_STATE/fail-list"
    if publish 1; then return 1; fi
    expect 'listing attempted' 1 "$(count '/issues?' "$FAKE_STATE/calls")"
    only_read_calls
}

bad_arguments_are_refused() {
    new_fixture
    for arguments in '' '1 --dry-run' '../1' '9'; do
        status=0
        # shellcheck disable=SC2086
        publish $arguments 2> "$fixture/errors" || status=$?
        expect "status for '$arguments'" 2 "$status"
        grep -q -e '^usage: ' -e '^no tickets: ' "$fixture/errors"
    done
    expect 'calls' '' "$(cat "$FAKE_STATE/calls")"
}

issue_forms_set_no_area_label() {
    # A form label is applied for anyone, which would defeat the area: rule.
    expect 'area labels in forms' '' "$(grep -rn 'area:' "$repo/.github/ISSUE_TEMPLATE" || true)"
}

dry_run_lists_the_sprint_1_tickets_and_writes_nothing() {
    new_fixture
    rm -rf "$sprint"
    cp -R "$repo/docs/specs/issues/sprint1" "$sprint"
    output=$(publish 1 --dry)
    expect 'tickets' 13 "$(printf '%s\n' "$output" | grep -c '^would create: ')"
    for code in $codes QLT-006 QLT-007 QLT-008; do
        printf '%s\n' "$output" | grep -q "^would create: $code - "
    done
    only_read_calls
}

dry_run_lists_the_sprint_2_tickets_and_writes_nothing() {
    new_fixture
    cp -R "$repo/docs/specs/issues/sprint2" "$fixture/docs/specs/issues/sprint2"
    output=$(publish 2 --dry)
    expected='FOOD-001 UI-004 SCAN-001 QLT-009 DAT-002 MEAL-001 ARC-002 DAT-003 SCAN-002
        FOOD-002 FOOD-003 MEAL-002 BAK-001 SCAN-003 SET-001 QLT-004 MEAL-003 FOOD-004 QLT-005'
    # shellcheck disable=SC2086
    expect 'tickets in order' "$(printf '%s ' $expected)" "$(printf '%s\n' "$output" |
        sed -n 's/^would create: \([A-Z]*-[0-9]*\) - .*/\1/p' | tr '\n' ' ')"
    printf '%s\n' "$output" | grep -qx 'would create milestone: v0.2.0'
    only_read_calls
}

# A dependency is a ticket of an earlier sprint, or one published earlier in the same sprint.
dependencies_come_before_the_tickets_that_need_them() {
    for file in "$repo"/docs/specs/issues/sprint*/[A-Z]*-[0-9][0-9][0-9]*.md; do
        awk '
            $1 == "id:" { id = $2 }
            $1 == "sprint:" { sprint = $2 }
            $1 == "order:" { order = $2 }
            /^depends_on:/ { sub(/^depends_on:/, ""); gsub(/[][,]/, " "); needs = $0 }
            NR > 1 && $0 == "---" { print id, sprint, order, needs; exit }
        ' "$file"
    done > "$work/graph"
    expect 'dependencies out of order' '' "$(awk '
        { sprint[$1] = $2; order[$1] = $3; for (i = 4; i <= NF; i++) needs[$1] = needs[$1] " " $i }
        END {
            for (id in needs) {
                count = split(needs[id], list, " ")
                for (i = 1; i <= count; i++) {
                    need = list[i]
                    if (!(need in sprint) || sprint[need] + 0 > sprint[id] + 0 ||
                        (sprint[need] == sprint[id] && order[need] + 0 >= order[id] + 0))
                        printf "%s needs %s; ", id, need
                }
            }
        }
    ' "$work/graph")"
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

expect 'gh used by the tests' "$work/bin/gh" "$(command -v gh)"

run dry_run_lists_the_sprint_1_tickets_and_writes_nothing
run dry_run_lists_the_sprint_2_tickets_and_writes_nothing
run dependencies_come_before_the_tickets_that_need_them
run published_tickets_are_not_created_again
run other_issues_do_not_block_publishing
run publishing_twice_creates_nothing_the_second_time
run existing_labels_and_milestone_are_reused
run closed_milestone_stops_before_any_write
run closed_milestone_stops_when_only_the_last_ticket_is_left
run body_has_no_frontmatter
run invalid_tickets_stop_before_any_call
run failed_issue_listing_creates_nothing
run bad_arguments_are_refused
run issue_forms_set_no_area_label

printf '%s passed, %s failed\n' "$passed" "$failed"
[ "$failed" -eq 0 ]
