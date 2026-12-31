#!/bin/sh
# Every check, the same locally and in CI: the scripts in scripts/checks/, their
# tests and those of the other scripts, then Spotless and Gradle's checks, and
# last that the build left the exported database schemas as git has them.
#
# Usage: sh scripts/check.sh [all|static|tests]
#
# "tests" runs the unit, screen and screenshot tests, and "static" everything
# else. "all", the default, runs the whole. Every failing script is reported
# before stopping. commit-message.sh is left to the commit-msg hook, as it needs
# a message.
set -eu

mode=${1-all}
case $#:$mode in
    0:all | 1:all | 1:static | 1:tests) ;;
    *)
        echo 'usage: sh scripts/check.sh [all|static|tests]' >&2
        exit 2
        ;;
esac

CDPATH='' cd -- "$(dirname -- "$0")/.."

if [ "$mode" != tests ]; then
    failed=''
    for script in scripts/checks/*.sh scripts/tests/*.sh; do
        [ "$script" != scripts/checks/commit-message.sh ] || continue
        echo "== $script"
        sh "$script" || failed="$failed $script"
    done
    if [ -n "$failed" ]; then
        echo "failed:$failed" >&2
        exit 1
    fi
fi

# "static" leaves out with -x exactly what "tests" runs: a task of "check" can
# then not fall out of both, in a new module either.
test_tasks='test verifyRoborazziDebug'
case $mode in
    all) set -- spotlessCheck check ;;
    static)
        set -- spotlessCheck check
        for task in $test_tasks; do set -- "$@" -x "$task"; done
        ;;
    tests) set -- $test_tasks ;;
esac

echo "== ./gradlew $*"
./gradlew "$@"

[ "$mode" != tests ] || exit 0

# The build rewrites the schemas before the tests read them, so a wrong one would
# pass them. Compared with the index, not HEAD: a new schema is accepted once it
# is staged. In CI the index is the commit.
echo '== core/data/schemas as in git'
status=$(git status --porcelain --untracked-files=all -- core/data/schemas)
# The second column is blank when the file is the one in the index.
unstaged=$(printf '%s\n' "$status" | sed -n '/^.[^ ]/p')
if [ -n "$unstaged" ]; then
    printf '%s\n' "$unstaged" >&2
    echo 'check.sh: the build changed or added these schemas.' >&2
    echo 'For a new database version, review them and "git add" them.' >&2
    echo 'Otherwise restore them and run "./gradlew clean": a released version never changes.' >&2
    exit 1
fi
