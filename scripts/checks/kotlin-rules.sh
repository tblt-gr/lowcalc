#!/bin/sh
# The code conventions of CONTRIBUTING.md that ktlint and its Compose rules have
# no rule for.
#
# Usage: sh scripts/checks/kotlin-rules.sh [root]
#
# Refuses !!, GlobalScope and runBlocking outside test sources, and a @Suppress
# without a reason anywhere. The reason is a comment on the line of the
# annotation, or alone on the line above.
. "$(dirname -- "$0")/lib/common.sh"

find_files '*.kt'
cp "$tmp/files" "$tmp/sources"
find_files '*.kts'
cat "$tmp/files" >> "$tmp/sources"

while IFS= read -r path; do
    case /$path in
        */src/test*/* | */src/androidTest*/*) production=0 ;;
        *) production=1 ;;
    esac
    tokenize "$path" all
    FILE=$path awk -F '\t' -v production="$production" '
        # Comment records say which lines are commented, they are not code.
        $2 == "c" { comment[$1] = 1; next }
        { n++; line[n] = $1; text[n] = $3; kind[n] = $2; code[$1] = 1 }

        function bad(i, what) { printf "%s:%d: %s\n", ENVIRON["FILE"], line[i], what }

        END {
            for (i = 1; i <= n; i++) {
                if (kind[i] == "w" && text[i] == "Suppress" && text[i + 1] == "(" && text[i - 1] != "fun") {
                    above = line[i] - 1
                    if (!(line[i] in comment) && !((above in comment) && !(above in code)))
                        bad(i, "@Suppress without a reason: add a comment on this line or above")
                }
                if (!production) continue
                # "!!=" is read as "!" and "!=".
                if (kind[i] == "p" && text[i] == "!" && text[i - 1] != "!" &&
                    (text[i + 1] == "!" || text[i + 1] == "!=") && line[i + 1] == line[i])
                    bad(i, "!!: handle the null")
                if (kind[i] == "w" && text[i] == "GlobalScope")
                    bad(i, "GlobalScope: use a scope that is cancelled with its owner")
                if (kind[i] == "w" && text[i] == "runBlocking")
                    bad(i, "runBlocking outside a test: suspend instead")
            }
        }
    ' "$tmp/tokens" >> "$tmp/report"
done < "$tmp/sources"
finish
