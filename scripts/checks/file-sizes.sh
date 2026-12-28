#!/bin/sh
# Limits a Kotlin file to 250 lines when it uses @Composable, 300 otherwise.
#
# Usage: sh scripts/checks/file-sizes.sh [root]
#
# scripts/file-size-allowlist.txt holds the exceptions, as "<lines> <path>". An
# entry that is no longer needed, or whose file grew, is refused.
. "$(dirname -- "$0")/lib/common.sh"

list=scripts/file-size-allowlist.txt
[ -f "$list" ] && cp "$list" "$tmp/list" || : > "$tmp/list"

# entry <path> <file>: print the number before that path in the file.
entry() {
    FILE=$1 awk '
        /^[0-9]+ / { path = $0; sub(/^[0-9]+ /, "", path) }
        /^[0-9]+ / && path == ENVIRON["FILE"] { print $1; exit }
    ' "$2"
}

find_files '*.kt'
: > "$tmp/limits"
while IFS= read -r path; do
    tokenize "$path"
    limit=$(awk -F '\t' '
        { kind[NR] = $2; text[NR] = $3 }
        $3 == "Composable" {
            # Back over a qualified name, to its "@" if it is an annotation.
            for (k = NR - 1; text[k] == "." && kind[k - 1] == "w"; k -= 2) continue
            if (text[k] == "@") composable = 1
        }
        END { print composable ? 250 : 300 }
    ' "$tmp/tokens")
    lines=$(awk 'END { print NR }' < "$path")
    printf '%s %s\n' "$limit" "$path" >> "$tmp/limits"
    recorded=$(entry "$path" "$tmp/list")
    if [ -z "$recorded" ] && [ "$lines" -gt "$limit" ]; then
        echo "$path:$((limit + 1)): $lines lines, limit $limit" >> "$tmp/report"
    elif [ -n "$recorded" ] && [ "$lines" -gt "$recorded" ]; then
        echo "$path:$((recorded + 1)): $lines lines, above its recorded $recorded" >> "$tmp/report"
    elif [ -n "$recorded" ] && [ "$lines" -le "$limit" ]; then
        echo "$path" >> "$tmp/within"
    fi
done < "$tmp/files"

number=0
: > "$tmp/seen"
touch "$tmp/within"
while IFS= read -r line || [ -n "$line" ]; do
    number=$((number + 1))
    case $line in
        '' | '#'*) continue ;;
    esac
    path=${line#* }
    reason=''
    if ! printf '%s\n' "$line" | grep -q '^[0-9][0-9]* .*\.kt$'; then
        reason="expected '<lines> <path>'"
    elif grep -qxF -- "$path" "$tmp/seen"; then
        reason="duplicate entry for $path"
    elif [ -z "$(entry "$path" "$tmp/limits")" ]; then
        reason="stale entry, no Kotlin file at $path"
    elif grep -qxF -- "$path" "$tmp/within"; then
        reason="$path is within the limit, remove the entry"
    fi
    [ -z "$reason" ] || echo "$list:$number: $reason" >> "$tmp/report"
    printf '%s\n' "$path" >> "$tmp/seen"
done < "$tmp/list"
finish
