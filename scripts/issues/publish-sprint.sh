#!/bin/sh
# Publish the tickets of one sprint as GitHub issues.
#
# Usage: sh scripts/issues/publish-sprint.sh <N> [--dry]
#
# A ticket already published (open or closed, with an area: label) is left as it
# is, so the script can be run again safely. --dry only reads from GitHub.
set -eu

root=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)

usage() {
    echo 'usage: publish-sprint.sh <sprint number> [--dry]' >&2
    exit 2
}

[ "$#" -ge 1 ] && [ "$#" -le 2 ] || usage
sprint=$1
case $sprint in
    '' | *[!0-9]*) usage ;;
esac
dry=false
if [ "$#" -eq 2 ]; then
    [ "$2" = '--dry' ] || usage
    dry=true
fi

dir="$root/docs/specs/issues/sprint$sprint"
[ -d "$dir" ] || {
    echo "no tickets: $dir does not exist" >&2
    exit 2
}
# gh resolves the repository from the current directory.
cd "$root"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
trap 'exit 1' INT TERM

# field <file> <key>: print one frontmatter value of a ticket.
field() {
    awk -v key="$2" '
        NR == 1 { if ($0 != "---") exit; next }
        $0 == "---" { exit }
        index($0, key ":") == 1 {
            value = substr($0, length(key) + 2)
            gsub(/^[ \t]+|[ \t]+$/, "", value)
            if (value ~ /^".*"$/) value = substr(value, 2, length(value) - 2)
            print value
            exit
        }
    ' "$1"
}

fail() {
    printf '%s\n' "$*" >&2
    exit 1
}

# body <file>: the ticket without its frontmatter.
body() {
    awk '
        NR == 1 && $0 == "---" { header = 1; next }
        header { if ($0 == "---") header = 0; next }
        !started && $0 == "" { next }
        { started = 1; print }
    ' "$1"
}

# Check every ticket before writing anything.
: > "$work/tickets"
for file in "$dir"/[A-Z]*-[0-9][0-9][0-9]*.md; do
    [ -f "$file" ] || fail "no tickets in $dir"
    for key in id title sprint release order area; do
        [ -n "$(field "$file" "$key")" ] || fail "$file: missing field '$key'"
    done
    [ "$(field "$file" sprint)" = "$sprint" ] || fail "$file: field 'sprint' is not $sprint"
    order=$(field "$file" order)
    case $order in
        *[!0-9]*) fail "$file: field 'order' is not a number" ;;
    esac
    [ -n "$(body "$file")" ] || fail "$file: empty body"
    printf '%s %s\n' "$order" "${file##*/}" >> "$work/tickets"
done
sort -n "$work/tickets" | cut -d ' ' -f 2- > "$work/files"

while IFS= read -r name; do
    field "$dir/$name" id
done < "$work/files" > "$work/ids"
duplicates=$(sort "$work/ids" | uniq -d)
[ -z "$duplicates" ] || fail "duplicate ticket id: $duplicates"

# Issues that may stand for a ticket. The repository is public, so only those
# with an "area:" label count: outsiders cannot set one. The REST API also
# returns pull requests, which are left out.
gh api 'repos/{owner}/{repo}/issues?state=all&per_page=100' --paginate \
    --jq '.[]
        | select(.pull_request | not)
        | select(any(.labels[]; .name | startswith("area:")))
        | [.number, .title] | @tsv' > "$work/issues"
gh label list --limit 200 --json name --jq '.[].name' > "$work/labels"
gh api 'repos/{owner}/{repo}/milestones?state=all&per_page=100' --paginate \
    --jq '.[] | [.state, .title] | @tsv' > "$work/milestones"

# published <ticket id>: print the number of its issue, or fail if there is none.
published() {
    awk -F '\t' -v prefix="$1 - " '
        index($2, prefix) == 1 { print $1; found = 1; exit }
        END { exit !found }
    ' "$work/issues"
}

# has_milestone <title> [state]
has_milestone() {
    awk -F '\t' -v title="$1" -v state="${2:-}" '
        $2 == title && (state == "" || $1 == state) { found = 1 }
        END { exit !found }
    ' "$work/milestones"
}

# gh cannot attach an issue to a closed milestone: stop before writing anything.
while IFS= read -r name; do
    file="$dir/$name"
    release=$(field "$file" release)
    if ! published "$(field "$file" id)" > /dev/null && has_milestone "$release" closed; then
        fail "milestone $release is closed: reopen it to publish into it"
    fi
done < "$work/files"

ensure_label() {
    ! grep -qxF -- "$1" "$work/labels" || return 0
    if "$dry"; then
        echo "would create label: $1"
    else
        gh label create "$1" --color ededed
    fi
    echo "$1" >> "$work/labels"
}

ensure_milestone() {
    ! has_milestone "$1" || return 0
    if "$dry"; then
        echo "would create milestone: $1"
    else
        gh api --method POST 'repos/{owner}/{repo}/milestones' -f "title=$1" > /dev/null
    fi
    printf 'open\t%s\n' "$1" >> "$work/milestones"
}

# The list is read on descriptor 3 so that gh cannot consume it from stdin.
while IFS= read -r name <&3; do
    file="$dir/$name"
    id=$(field "$file" id)
    title="$id - $(field "$file" title)"
    if number=$(published "$id"); then
        echo "already published: $title (#$number)"
        continue
    fi
    label="area:$(field "$file" area)"
    release=$(field "$file" release)
    ensure_label "$label"
    ensure_milestone "$release"
    if "$dry"; then
        echo "would create: $title"
    else
        body "$file" > "$work/body"
        gh issue create --title "$title" --label "$label" --milestone "$release" \
            --body-file - < "$work/body"
    fi
done 3< "$work/files"
