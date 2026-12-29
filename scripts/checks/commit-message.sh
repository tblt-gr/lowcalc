#!/bin/sh
# Checks a commit message, or a pull request title, read on standard input.
#
# Usage: sh scripts/checks/commit-message.sh [--title] < message
#
# With --title, for a pull request title, which becomes the commit on main: of
# the messages written by git only Revert "..." is accepted, no CI skip marker
# is, and "#" does not start a comment. Without it:
#
# - Git comment lines and everything after the scissors line are ignored. They start
#   with "#", or with COMMIT_COMMENT, which the hook takes from the git settings.
# - The message is the subject line only. Those written by git keep their body.
# - Messages written by git are accepted: merges, reverts, fixup!, squash! and
#   amend!. No message may hold a Co-Authored-By line.
# - The " (#12)" suffix of a squash merge is not counted in the 72 characters.
# - Dependency bumps titled "chore(deps): bump ..." may be longer, since
#   Dependabot does not shorten package names.
set -eu
export LC_ALL=C
export COMMIT_COMMENT="${COMMIT_COMMENT:-#}"

case $#:${1:-} in
    0:) title_only=0 ;;
    1:--title) title_only=1 ;;
    *)
        echo 'usage: commit-message.sh [--title] < message' >&2
        exit 2
        ;;
esac

exec awk -v title_only="$title_only" '
    function bad(reason) {
        printf "commit-message:%d: %s\n", NR ? NR : 1, reason
        failed = 1
    }

    function check(title,    subject, characters) {
        if (title_only && tolower(title) ~ /\[(skip ci|ci skip|no ci|skip actions|actions skip)\]/)
            bad("CI skip marker, the commit on main would not be checked")
        if (title ~ /^Revert "/ ||
            !title_only && title ~ /^(Merge (branch|branches|remote-tracking branch|pull request|tag|commit) |Reapply "|(fixup|squash|amend)! )/) {
            written_by_git = 1
            return
        }
        sub(/ \(#[0-9]+\)$/, "", title)
        if (title !~ /^(feat|fix|docs|style|refactor|perf|test|build|ci|chore|revert)(\([a-z0-9._\/-]+\))?!?: [^ ]/) {
            bad("not a Conventional Commits subject, type(scope): subject")
            return
        }
        subject = title
        sub(/^[^:]*: /, "", subject)
        if (subject ~ /^[A-Z]/) bad("subject starts with a capital")
        if (title ~ /\.$/) bad("subject ends with a period")
        # UTF-8 continuation bytes are not characters.
        characters = title
        gsub(/[\200-\277]/, "", characters)
        if (length(characters) > 72 && title !~ /^chore\(deps(-dev)?\): bump /)
            bad("first line has " length(characters) " characters, 72 at most")
    }

    !title_only && index($0, ENVIRON["COMMIT_COMMENT"]) == 1 {
        if (substr($0, length(ENVIRON["COMMIT_COMMENT"]) + 1) ~ /^ -+ >8 -+/) exit
        next
    }
    { sub(/\r$/, "") }
    tolower($0) ~ /^[ \t]*co-authored-by[ \t]*:/ { bad("Co-Authored-By lines are not allowed") }
    !seen && /[^ \t]/ { seen = 1; check($0); next }
    /[^ \t]/ && !written_by_git && !body { body = 1; bad("body, the message is the subject line only") }
    END {
        if (!seen) { print "commit-message:1: empty message"; failed = 1 }
        exit failed
    }
'
