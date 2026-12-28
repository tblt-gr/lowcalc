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
