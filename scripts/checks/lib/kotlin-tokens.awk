# Splits Kotlin into "line<TAB>kind<TAB>text" tokens, so that the checks never
# read comments or mistake the inside of a string for code.
# Kinds: w word, n number, s string (without its templates), p punctuation.
# The code inside a string template produces no token.
#
# With -v all=1, that code produces its tokens too, before the one of its string,
# and each line of a comment that has a letter gives a "c" token without text.

function emit(kind, text, line) {
    if (top == 0 || all) print line "\t" kind "\t" text
}

# note <first line>: the comment from there to this line says something.
function note(first,    line) {
    if (all && said) for (line = first; line <= NR; line++) print line "\tc\t"
}

# take <kind>: emit what the last match() found at the current position.
function take(kind) {
    emit(kind, substr(rest, 1, RLENGTH), NR)
    i += RLENGTH
}

function open_string(kind) {
    mode[++top] = kind
    value[top] = ""
    start[top] = NR
}

function close_string(    text, line) {
    text = value[top]
    line = start[top]
    top--
    gsub(/\t/, " ", text)
    emit("s", text, line)
}

function append(text) { value[top] = value[top] text }

function in_string(    raw) {
    raw = mode[top] == "raw"
    # Of more than three quotes, the last three close the string.
    if (raw && substr(rest, 1, 3) == "\"\"\"" && substr(rest, 4, 1) != "\"") {
        close_string()
        i += 3
    } else if (!raw && c == "\"") {
        close_string()
        i++
    } else if (!raw && c == "\\") {
        append(" ")
        i += substr(rest, 2, 1) == "u" ? 6 : 2
    } else if (two == "${") {
        append(" ")
        mode[++top] = "code"
        braces[top] = 0
        i += 2
    } else if (match(rest, /^\$[A-Za-z_][A-Za-z0-9_]*/)) {
        append(" ")
        i += RLENGTH
    } else {
        append(c)
        i++
    }
}

function in_code() {
    if (two == "/*") {
        comments++
        opened = NR
        said = 0
        i += 2
    } else if (substr(rest, 1, 3) == "\"\"\"") {
        open_string("raw")
        i += 3
    } else if (c == "\"") {
        open_string("string")
        i++
    } else if (match(rest, /^'(\\.[^']*|[^'\\]+)'/) || match(rest, /^[ \t]+/)) {
        i += RLENGTH
    } else if (match(rest, /^0[xXbB][0-9A-Fa-f_]+[uUL]*/) ||
        match(rest, /^[0-9][0-9_]*(\.[0-9][0-9_]*)?([eE][+-]?[0-9]+)?[fFuUL]*/)) {
        take("n")
    } else if (match(rest, /^[A-Za-z_][A-Za-z0-9_]*/) || match(rest, /^`[^`]*`/)) {
        take("w")
    } else if (c == "}" && top > 0 && braces[top] == 0) {
        top--
        i++
    } else if (match(rest, /^(==|!=|<=|>=|\+=|-=|\*=|\/=|->|\?:)/)) {
        take("p")
    } else {
        if (c == "{") braces[top]++
        if (c == "}") braces[top]--
        emit("p", c, NR)
        i++
    }
}

{
    sub(/\r$/, "")
    i = 1
    while (i <= length($0)) {
        rest = substr($0, i)
        c = substr(rest, 1, 1)
        two = substr(rest, 1, 2)
        if (comments) {
            # Kotlin block comments nest.
            if (two == "*/" && !--comments) note(opened)
            if (two == "/*") comments++
            if (c ~ /[A-Za-z]/) said = 1
            i += (two == "*/" || two == "/*") ? 2 : 1
        } else if (mode[top] == "string" || mode[top] == "raw") {
            in_string()
        } else if (two == "//") {
            said = substr(rest, 3) ~ /[A-Za-z]/
            note(NR)
            break
        } else {
            in_code()
        }
    }
    if (mode[top] == "string") close_string()
    else if (mode[top] == "raw") append(" ")
}
