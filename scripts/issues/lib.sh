# shellcheck shell=sh
# Helpers shared by the issue scripts. Source this file, do not run it.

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

# list_ticket_issues <file>: write "number<TAB>state_reason<TAB>title" for every
# issue that may stand for a ticket. The repository is public, so only issues
# with an "area:" label count: outsiders cannot set one. The REST API also
# returns pull requests, which are left out.
list_ticket_issues() {
    gh api 'repos/{owner}/{repo}/issues?state=all&per_page=100' --paginate \
        --jq '.[]
            | select(.pull_request | not)
            | select(any(.labels[]; .name | startswith("area:")))
            | [.number, .state_reason, .title] | @tsv' > "$1"
}

# find_issue <list> <ticket id> [state_reason]: print the number of the first
# issue of that ticket, or fail if there is none.
find_issue() {
    awk -F '\t' -v prefix="$2 - " -v reason="${3:-}" '
        index($3, prefix) == 1 && (reason == "" || $2 == reason) {
            print $1
            found = 1
            exit
        }
        END { exit !found }
    ' "$1"
}
