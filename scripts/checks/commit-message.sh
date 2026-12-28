#!/bin/sh
# Checks a commit message, or a pull request title, read on standard input.
#
# Usage: sh scripts/checks/commit-message.sh < message
#
# - Git comment lines and everything after the scissors line are ignored.
# - Messages written by git are accepted: merges, reverts, fixup!, squash! and
#   amend!. No message may hold a Co-Authored-By line.
# - The " (#12)" suffix of a squash merge is not counted in the 72 characters.
# - Dependency bumps titled "chore(deps): bump ..." may be longer, since
#   Dependabot does not shorten package names.
set -eu
export LC_ALL=C

exec awk '
    function bad(reason) {
        printf "commit-message:%d: %s\n", NR ? NR : 1, reason
        failed = 1
    }

    function check(title,    subject, characters) {
        if (title ~ /^(Merge (branch|branches|remote-tracking branch|pull request|tag|commit) |Revert "|Reapply "|(fixup|squash|amend)! )/) return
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

    /^# -+ >8 -+/ { exit }
    /^#/ { next }
    { sub(/\r$/, "") }
    tolower($0) ~ /^[ \t]*co-authored-by[ \t]*:/ { bad("Co-Authored-By lines are not allowed") }
    !seen && /[^ \t]/ { seen = 1; check($0) }
    END {
        if (!seen) { print "commit-message:1: empty message"; failed = 1 }
        exit failed
    }
'
