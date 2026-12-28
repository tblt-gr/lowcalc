#!/bin/sh
# Mark the tickets whose issue was closed as completed: their box in the sprint
# ROADMAP.md is ticked and their frontmatter gets "status: done". Nothing is
# ever unticked. Review and commit the result.
#
# Usage: sh scripts/issues/sync-roadmap.sh [--dry]
set -eu

root=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
. "$root/scripts/issues/lib.sh"

usage() {
    echo 'usage: sync-roadmap.sh [--dry]' >&2
    exit 2
}

[ "$#" -le 1 ] || usage
dry=false
if [ "$#" -eq 1 ]; then
    [ "$1" = '--dry' ] || usage
    dry=true
fi
cd "$root"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
trap 'exit 1' INT TERM

# The REST API, because older gh versions cannot list why an issue was closed.
# It returns pull requests too, which are left out.
gh api 'repos/{owner}/{repo}/issues?state=closed&per_page=100' --paginate \
    --jq '.[] | select(.pull_request | not) | [.state_reason, .title] | @tsv' \
    > "$work/issues"

# An issue closed as "not planned" or "duplicate" does not count.
completed() {
    awk -F '\t' -v prefix="$1 - " \
        '$1 == "completed" && index($2, prefix) == 1 { found = 1 } END { exit !found }' \
        "$work/issues"
}

# rewrite <file> <awk program>: edit in place, keeping the file permissions.
rewrite() {
    awk -v id="$id" "$2" "$1" > "$work/rewrite"
    cat "$work/rewrite" > "$1"
}

for file in "$root"/docs/specs/issues/sprint*/[A-Z]*-[0-9][0-9][0-9]*.md; do
    [ -f "$file" ] || continue
    id=$(field "$file" id)
    [ -n "$id" ] || fail "$file: missing field 'id'"
    [ "$(field "$file" status)" != 'done' ] || continue
    completed "$id" || continue
    if "$dry"; then
        echo "would mark done: $id"
        continue
    fi
    rewrite "${file%/*}/ROADMAP.md" '
        index($0, "- [ ] [" id "]") == 1 { $0 = "- [x]" substr($0, 6) }
        { print }
    '
    rewrite "$file" '
        NR == 1 && $0 == "---" { header = 1; print; next }
        header && $0 == "---" { header = 0 }
        header && /^status:/ { $0 = "status: done" }
        { print }
    '
    echo "marked done: $id"
done
