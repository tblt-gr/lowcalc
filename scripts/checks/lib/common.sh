# Sourced by the checks that read a source tree, with their arguments.
# Moves to the root to check and provides $tmp, find_files, tokenize and finish.
set -eu
export LC_ALL=C

lib=$(CDPATH='' cd -- "$(dirname -- "$0")/lib" && pwd)
root=${1:-$lib/../../..}
[ -d "$root" ] || {
    printf '%s:1: not a directory\n' "$root" >&2
    exit 1
}
CDPATH='' cd -- "$root"

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
trap 'exit 1' INT TERM
: > "$tmp/report"

# find_files <name pattern>: list the files into $tmp/files, as paths from the
# root. Build output and private folders are left out.
find_files() {
    find . \( -name build -o -name .gradle -o -name .git -o -name .claude \) -prune \
        -o -type f -name "$1" -print > "$tmp/found"
    sed 's|^\./||' "$tmp/found" > "$tmp/files"
}

# tokenize <Kotlin file> [all]: write its tokens into $tmp/tokens. With "all",
# also those of string templates, and a "c" token on each commented line.
tokenize() { awk -v all="${2:+1}" -f "$lib/kotlin-tokens.awk" < "$1" > "$tmp/tokens"; }

# finish: print the violations and exit with the verdict.
finish() {
    cat "$tmp/report"
    [ ! -s "$tmp/report" ] || exit 1
    exit 0
}
