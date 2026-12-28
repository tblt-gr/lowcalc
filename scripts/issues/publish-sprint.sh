#!/bin/sh
# Publish the tickets of one sprint as GitHub issues.
#
# Usage: sh scripts/issues/publish-sprint.sh <N> [--dry]
#
# A ticket already published (open or closed) is left as it is, so the script
# can be run again safely. --dry only reads from GitHub.
set -eu

root=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
. "$root/scripts/issues/lib.sh"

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

gh issue list --state all --limit 1000 --json title --jq '.[].title' > "$work/issues"
gh label list --limit 200 --json name --jq '.[].name' > "$work/labels"
gh api 'repos/{owner}/{repo}/milestones?state=all&per_page=100' --paginate \
    --jq '.[].title' > "$work/milestones"

published() {
    awk -v prefix="$1 - " 'index($0, prefix) == 1 { found = 1 } END { exit !found }' "$work/issues"
}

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
    ! grep -qxF -- "$1" "$work/milestones" || return 0
    if "$dry"; then
        echo "would create milestone: $1"
    else
        gh api --method POST 'repos/{owner}/{repo}/milestones' -f "title=$1" > /dev/null
    fi
    echo "$1" >> "$work/milestones"
}

# The list is read on descriptor 3 so that gh cannot consume it from stdin.
while IFS= read -r name <&3; do
    file="$dir/$name"
    id=$(field "$file" id)
    title="$id - $(field "$file" title)"
    if published "$id"; then
        echo "already published: $title"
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
