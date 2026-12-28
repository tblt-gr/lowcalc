#!/bin/sh
# Refuses colours, dimensions and user text written in Kotlin code. Values
# belong to the theme of core/designsystem, text to string resources.
#
# Usage: sh scripts/checks/design-values.sh [root]
#
# Left out: that theme folder, *Previews.kt and test sources. Accepted: 0.dp and
# 0.sp, Color.Transparent and Color.Unspecified. User text is a literal with a
# letter, in the text of Text() or in contentDescription. Text passed to other
# parameters is left to review.
. "$(dirname -- "$0")/lib/common.sh"

find_files '*.kt'
while IFS= read -r path; do
    case /$path in
        *Previews.kt | */src/test/* | */src/androidTest/*) continue ;;
        /core/designsystem/*/theme/*) continue ;;
    esac
    tokenize "$path"
    FILE=$path awk -F '\t' '
        { n++; line[n] = $1; kind[n] = $2; text[n] = $3 }

        function bad(i, what) {
            printf "%s:%d: hard-coded %s\n", ENVIRON["FILE"], line[i], what
        }

        function punct(i, symbol) { return kind[i] == "p" && text[i] == symbol }

        function zero(number) { return number ~ /^[0._]+[fFL]?$/ }

        # A string with a letter, accented or not, outside its format specifiers.
        function user_text(i,    value) {
            if (kind[i] != "s") return 0
            value = text[i]
            gsub(/%[-0-9.,+#(]*[A-Za-z]/, "", value)
            # \303 starts the accented letters, and also the signs × (\227) and ÷ (\267).
            return value ~ /[A-Za-z]|\303[\200-\226\230-\266\270-\277]/
        }

        # Whether token i closes the condition of an if.
        function closes_condition(i,    depth) {
            if (!punct(i, ")")) return 0
            for (; i > 0; i--) {
                if (punct(i, ")")) depth++
                else if (punct(i, "(") && !--depth) return text[i - 1] == "if"
            }
            return 0
        }

        # Whether an expression can go on past the line break after token i.
        function continues(i) {
            return text[i] ~ /^(=|else|\+|\?:)$/ || text[i + 1] ~ /^(else|\+|\?:)$/ || closes_condition(i)
        }

        # Reads the expression at token j and returns the index of its end. When
        # reporting, refuses the user text that is not nested in a call or block.
        function expression(j, reporting, ends_with_line,    depth) {
            for (; j <= n; j++) {
                if (kind[j] == "p") {
                    if (text[j] ~ /^[([{]$/) depth++
                    else if (text[j] ~ /^[])}]$/) { if (!depth) break; depth-- }
                    else if (text[j] == "," && !depth) break
                }
                if (depth) continue
                if (reporting && user_text(j)) bad(j, "text \"" text[j] "\": use a string resource")
                if (ends_with_line && line[j + 1] != line[j] && !continues(j)) break
            }
            return j
        }

        # The text argument is the one named "text", or the first one unnamed.
        function text_call(j,    position, name) {
            for (position = 1; j <= n && !punct(j, ")"); position++) {
                name = position == 1 ? "text" : ""
                if (kind[j] == "w" && punct(j + 1, "=")) { name = text[j]; j += 2 }
                j = expression(j, name == "text", 0)
                if (!punct(j, ",")) break
                j++
            }
        }

        END {
            for (i = 1; i <= n; i++) {
                if (kind[i] == "n" && punct(i + 1, ".") && text[i + 2] ~ /^(dp|sp)$/ && !zero(text[i]))
                    bad(i, "dimension " text[i] "." text[i + 2] ": use the theme")
                if (kind[i] != "w") continue
                if (text[i] == "Dp" && punct(i + 1, "(") && kind[i + 2] == "n" && !zero(text[i + 2]))
                    bad(i, "dimension Dp(" text[i + 2] "): use the theme")
                if (text[i] == "Color" && punct(i + 1, "(") &&
                    (kind[i + 2] == "n" || (text[i + 2] == "red" && kind[i + 4] == "n")))
                    bad(i, "color Color(...): use the theme")
                if (text[i] == "Color" && punct(i + 1, ".") &&
                    text[i + 2] ~ /^(Black|DarkGray|Gray|LightGray|White|Red|Green|Blue|Yellow|Cyan|Magenta|BLACK|DKGRAY|GRAY|LTGRAY|WHITE|RED|GREEN|BLUE|YELLOW|CYAN|MAGENTA|parseColor|hsl|hsv)$/)
                    bad(i, "color Color." text[i + 2] ": use the theme")
                if (text[i] == "contentDescription" && punct(i + 1, "="))
                    expression(i + 2, 1, 1)
                if (text[i] ~ /^(Text|BasicText)$/ && punct(i + 1, "(") && text[i - 1] !~ /^(fun|class)$/)
                    text_call(i + 2)
            }
        }
    ' "$tmp/tokens" >> "$tmp/report"
done < "$tmp/files"
finish
