#!/bin/sh
# Tests for scripts/checks/, scripts/check.sh and .githooks/, on throwaway trees.
set -eu

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
trap 'exit 1' INT TERM
shell=${SHELL_UNDER_TEST:-sh}
failed=0
# A hook that runs these tests must not lend its repository to them.
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE

screen=feature/day/src/main/kotlin/demo/DayScreen.kt
domain=core/domain/src/main/kotlin/demo
list=scripts/file-size-allowlist.txt

# new_root: an empty tree, with a space in its path.
new_root() { root=$(mktemp -d "$work/a root.XXXXXX"); }

# file <path> <line>...
file() {
    target="$root/$1"
    shift
    mkdir -p "$(dirname -- "$target")"
    printf '%s\n' "$@" > "$target"
}

# sized <path> <lines> [first line]
sized() {
    mkdir -p "$(dirname -- "$root/$1")"
    awk -v total="$2" -v first="${3:-// filler}" \
        'BEGIN { print first; for (i = 2; i <= total; i++) print "// filler" }' > "$root/$1"
}

# run <directory> <command>...: sets $status and $output.
run() {
    directory=$1
    shift
    status=0
    output=$(cd "$directory" && "$@" 2>&1) || status=$?
}

# run_check <check>: from another directory.
run_check() { run / "$shell" "$repo/scripts/checks/$1.sh" "$root" < /dev/null; }

report() {
    failed=$((failed + 1))
    printf 'FAIL %s: status %s\n' "$1" "$status"
    printf '%s\n' "$output" | sed 's/^/     /'
}

# passes <label>: the last run succeeded silently.
passes() {
    [ "$status" -eq 0 ] && [ -z "$output" ] || report "$1 should pass"
}

# fails <label> <text>: the last run exited 1 and printed the text.
fails() {
    case $status:$output in
        1:*"$2"*) ;;
        *) report "$1 should fail with '$2'" ;;
    esac
}

# commit-message.sh

# message <text>, where \n separates lines.
message() {
    status=0
    output=$(printf '%b\n' "$1" | "$shell" "$repo/scripts/checks/commit-message.sh" 2>&1) || status=$?
}

a72='feat: aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa'

while IFS= read -r text; do
    message "$text"
    passes "message '$text'"
done << EOF
feat(day): add recap card
fix!: drop column
refactor(core-data)!: split the store
feat: add stuff\n\n# Please enter the message.\n# Changes to be committed:
feat: add stuff\n  \n\t
feat: add stuff\n# ------------------------ >8 ------------------------\ndiff --git a/x b/x\n+a body
$a72
$a72 (#12)
${a72%aaaaaa}éééééé
chore(deps): bump io.github.takahirom.roborazzi:roborazzi-compose from 1.84.0 to 1.85.0
chore(deps-dev): bump org.jetbrains.kotlin:kotlin-metadata-jvm from 2.5.0 to 2.5.10
# Please enter the message.\n\nfeat: add stuff\n# Co-Authored-By: A
feat: add stuff\n# ------------------------ >8 ------------------------\nCo-Authored-By: A
Merge branch 'main' into feat/DOM-001-targets
Merge remote-tracking branch 'origin/main'
Merge pull request #3 from a/b
Revert "feat: add a very long subject that is quoted by git, whatever its length" (#14)
Reapply "feat: add stuff"
fixup! feat: add stuff
squash! feat: add stuff
amend! feat: add stuff
Merge branch 'main' into feat/DOM-001-targets\n\n# Conflicts:\n#\tapp/build.gradle.kts
Merge tag 'v0.1.0'\n\nNotes of the tag.
Revert "feat: add stuff"\n\nThis reverts commit 0123456789abcdef.
Reapply "feat: add stuff"\n\nThis reverts commit 0123456789abcdef.
squash! feat: add stuff\n\nWhat the squash adds.
amend! feat: add stuff\n\nfeat: add other stuff
EOF

# <line>|<reason>|<message>
while IFS='|' read -r line reason text; do
    message "$text"
    fails "message '$text'" "commit-message:$line: $reason"
done << EOF
1|not a Conventional Commits|Add stuff
1|not a Conventional Commits|feature: add stuff
1|not a Conventional Commits|feat:add stuff
1|not a Conventional Commits|feat(): add stuff
1|not a Conventional Commits|Merge the two screens
1|not a Conventional Commits|Revert the change
3|body, the message is the subject line only|feat: add stuff\n\nWhy, in a body.
2|body, the message is the subject line only|feat: add stuff\nwith no blank line
3|body, the message is the subject line only|chore: add checks\n\nCloses #4\nRefs #5
3|body, the message is the subject line only|revert: add stuff\n\nWhy.
3|body, the message is the subject line only|feat: add stuff\n\nSigned-off-by: A <a@example.org>
2|not a Conventional Commits|# comment\nAdd stuff
1|empty message|
1|empty message|# only comments
1|subject starts with a capital|feat: Add.
1|subject ends with a period|feat: Add.
1|subject ends with a period|feat: add stuff. (#12)
1|first line has 73 characters|${a72}a
1|first line has 73 characters|${a72}a (#12)
1|first line has|chore: bump io.github.takahirom.roborazzi:roborazzi-compose from 1.84.0 to 1.85.0
3|Co-Authored-By|feat: add stuff\n\nCo-Authored-By: A <a@example.org>
3|Co-Authored-By|feat: add stuff\n\nco-authored-by: A
3|Co-Authored-By|feat: add stuff\n\nCO-AUTHORED-BY : A
3|Co-Authored-By|Merge branch x\n\nCo-authored-by: A
EOF

# commit-message.sh --title: a pull request title, which becomes the commit on main.

# pr_title <title>
pr_title() {
    status=0
    output=$(printf '%s\n' "$1" | "$shell" "$repo/scripts/checks/commit-message.sh" --title 2>&1) || status=$?
}

while IFS= read -r text; do
    pr_title "$text"
    passes "title '$text'"
done << EOF
feat(day): add recap card
$a72
Revert "feat: add a very long subject that is quoted by git, whatever its length"
chore(deps): bump io.github.takahirom.roborazzi:roborazzi-compose from 1.84.0 to 1.85.0
docs: explain why CI may skip a job
EOF

while IFS='|' read -r reason text; do
    pr_title "$text"
    fails "title '$text'" "commit-message:1: $reason"
done << EOF
not a Conventional Commits|fixup! feat: add stuff
not a Conventional Commits|squash! feat: add stuff
not a Conventional Commits|amend! feat: add stuff
not a Conventional Commits|Merge branch 'main' into feat/DOM-001-targets
not a Conventional Commits|Merge remote-tracking branch 'origin/main'
not a Conventional Commits|Merge pull request #3 from a/b
not a Conventional Commits|Reapply "feat: add stuff"
not a Conventional Commits|# feat: add stuff
empty message|
CI skip marker|feat: add stuff [skip ci]
CI skip marker|feat: add stuff [ci skip]
CI skip marker|feat: add stuff [no ci]
CI skip marker|feat: add [skip actions] stuff
CI skip marker|feat: add stuff [actions skip]
CI skip marker|feat: add stuff [Skip CI] (#12)
CI skip marker|Revert "feat: add stuff [skip ci]"
EOF

status=0
output=$("$shell" "$repo/scripts/checks/commit-message.sh" --titel < /dev/null 2>&1) || status=$?
case $status:$output in
    2:*usage*) ;;
    *) report 'an unknown option should be refused' ;;
esac

# design-values.sh

new_root
mkdir -p "$root/$(dirname "$screen")"
cat > "$root/$screen" << 'EOF'
// Color.Red at 12.dp: Text("Journée")
/**
 * contentDescription = "Retour", 14.sp
 * /* nested */ Color(0xFF000000)
 */
val url = "https://example.org" /* 12.dp */
val quote = '"' // 12.dp
fun `shows 12.dp`() = Unit
val gap = LowCalcTheme.spacing.md
val zero = listOf(0.dp, 0.0.dp, 0f.sp, count.dp, size2.dp, Dp(width))
val colors = listOf(Color.Transparent, Color.Unspecified, MaterialTheme.colorScheme.primary, Color(argb))
Text(stringResource(R.string.day_title))
Text(text = title, modifier = Modifier.testTag("day-title"))
Text("")
Text("–")
Text("$count")
Text("${a.joinToString(" ")} %")
Text("%.1f".format(value))
Text(format(value, "kcal"))
const val ROUTE = "day"
val tag = Modifier.testTag("Text(\"x\")")
@Preview(name = "Dark")
Icon(icon, contentDescription = null)
Icon(icon, contentDescription = stringResource(R.string.back))
semantics {
    contentDescription = label
    testTag = "back"
}
semantics {
    contentDescription = describe(total)
    testTag = "day-total"
}
val contentDescription = stringResource(R.string.back)
val tag = "back-button"
Text("×")
Text("÷")
Text("$a × $b")
fun Text(value: String = "x") = Unit
EOF
file core/designsystem/src/main/kotlin/demo/theme/Values.kt \
    'val accent = Color(0xFF93C4A5)' 'val gap = 12.dp' 'val body = 14.sp'
file feature/day/src/main/kotlin/demo/DayPreviews.kt 'fun preview() = Text("Poulet", Modifier.size(12.dp))'
file feature/day/src/test/kotlin/demo/DayTest.kt 'val label = Text("Journée")'
file feature/day/src/androidTest/kotlin/demo/DayTest.kt 'val gap = 12.dp'
run_check design-values
passes 'accepted design values'

# <line>|<reason>|<code>
while IFS='|' read -r line reason code; do
    new_root
    file "$screen" "$(printf '%b' "$code")"
    run_check design-values
    fails "'$code'" "$screen:$line: hard-coded $reason"
done << 'EOF'
1|color|val a = Color(0xFF93C4A5)
1|color|val a = Color(red = 1f, green = 0f, blue = 0f)
1|color|val a = Color(255, 0, 0)
1|color|val a = Color.Red
1|color|val a = Color.White.copy(alpha = half)
1|color|val a = android.graphics.Color.parseColor(raw)
1|dimension 12.dp|val a = 12.dp
1|dimension 1.5.dp|val a = 1.5.dp
1|dimension 14.sp|val a = 14.sp
1|dimension 16f.sp|val a = 16f.sp
1|dimension|val a = Dp(12f)
3|dimension 12.dp|val a = """\n  // not a comment\n""" + 12.dp
1|text "Journée"|Text("Journée")
1|text|BasicText("Day")
1|text|Text(text = "Journée")
1|text|Text(modifier = Modifier.padding(gap), text = "Journée")
1|text|Text(if (done) "Fait" else name)
1|text|Text(name ?: "Inconnu")
1|text|Text("$count kcal")
1|text|Text("à")
2|text "Journée"|Text(\n    "Journée",\n)
3|text|Text(\n    modifier = Modifier,\n    text = "Journée",\n)
1|text "Retour"|Icon(icon, contentDescription = "Retour")
1|text|Modifier.semantics { contentDescription = "Retour" }
1|text|Icon(icon, contentDescription = if (open) "Fermer" else null)
3|text|Icon(\n    contentDescription =\n        "Retour",\n)
3|text "Fermer"|semantics {\n    contentDescription = if (isOpen(menu))\n        "Fermer"\n    else label\n}
4|text "Ouvrir"|semantics {\n    contentDescription = if (open) label\n    else\n        "Ouvrir"\n}
EOF

new_root
file feature/day/src/main/kotlin/demo/theme/Values.kt 'val gap = 12.dp'
run_check design-values
fails 'a theme folder outside the design system' 'theme/Values.kt:1: hard-coded dimension'

# file-sizes.sh

new_root
sized "$screen" 250 '@Composable fun Day() = Unit'
sized "$domain/Big.kt" 300
sized "$domain/Doc.kt" 300 '/** Not a @Composable. */'
sized "$domain/Import.kt" 300 'import androidx.compose.runtime.Composable'
run_check file-sizes
passes 'files at their limit'

# <lines>|<limit>|<first line>
while IFS='|' read -r lines limit first; do
    new_root
    sized "$screen" "$lines" "$first"
    run_check file-sizes
    fails "$lines lines" "$screen:$lines: $lines lines, limit $limit"
done << 'EOF'
251|250|@Composable fun Day() = Unit
251|250|val slot: @androidx.compose.runtime.Composable () -> Unit = {}
301|300|package demo
EOF

# allowed <entry>...
allowed() { file "$list" '# comment' "$@"; }

new_root
allowed "320 $domain/A b.kt"
for lines in 320 310; do
    sized "$domain/A b.kt" "$lines"
    run_check file-sizes
    passes "an exception covering $lines lines"
done
sized "$domain/A b.kt" 321
run_check file-sizes
fails 'an exceeded exception' "$domain/A b.kt:321: 321 lines, above its recorded 320"

new_root
allowed "320 $domain/Gone.kt"
run_check file-sizes
fails 'a stale exception' "$list:2: stale entry"
sized "$domain/Gone.kt" 300
run_check file-sizes
fails 'a useless exception' "$list:2: $domain/Gone.kt is within the limit"
sized "$domain/Gone.kt" 320
allowed "$domain/Gone.kt"
run_check file-sizes
fails 'an entry without size' "$list:2: expected"
allowed "320 $domain/Gone.kt" "330 $domain/Gone.kt"
run_check file-sizes
fails 'a duplicate entry' "$list:3: duplicate entry"

status=0
output=$(grep -v -e '^#' -e '^$' "$repo/$list" 2>&1) || status=$?
[ "$status" -eq 1 ] || report 'the repository exception list should be empty'

# module-boundaries.sh

# module <path> <line>...
module() {
    path=$1
    shift
    file "$path/build.gradle.kts" 'dependencies {' "$@" '}'
}

new_root
module app '    implementation(project(":core:data"))' '    implementation(projects.feature.day)'
module core/data '    implementation(project(":core:domain"))'
module feature/day '    implementation(project(":core:domain"))' \
    '    implementation(projects.core.designsystem)' '    // implementation(project(":core:data"))' \
    '    testImplementation(testFixtures(project(":core:domain")))'
module core/domain '    testImplementation(testFixtures(project(":core:domain")))'
file "$domain/Model.kt" 'import kotlin.math.floor' '// import android.util.Log' 'val a = "import android"'
file core/data/src/main/kotlin/Db.kt 'import android.content.Context'
run_check module-boundaries
passes 'allowed dependencies'

# <module>|<forbidden dependency>|<line of the build file>
while IFS='|' read -r path forbidden code; do
    new_root
    module "$path" "    $code"
    run_check module-boundaries
    fails "$path: $code" "$path/build.gradle.kts:2: :$(echo "$path" | tr / :) must not depend on $forbidden"
done << 'EOF'
feature/day|:core:data|implementation(project(":core:data"))
feature/day|:core:data|implementation(projects.core.data)
feature/day|:core:data|testImplementation(project(path = ":core:data"))
feature/day|:feature:meals|implementation(project(":feature:meals"))
feature/day|:feature:meals|implementation(projects.feature.meals)
feature/day|:app|implementation(project(":app"))
core/domain|:core:designsystem|implementation(project(":core:designsystem"))
core/domain|:core:data|implementation(projects.core.data)
core/data|:core:designsystem|implementation(project(":core:designsystem"))
core/designsystem|:core:domain|implementation(project(":core:domain"))
core/other|:core:domain|implementation(project(":core:domain"))
EOF

new_root
module feature/day '    implementation(' '        project(' '            ":core:data",' '        ),' '    )'
run_check module-boundaries
fails 'a dependency over several lines' 'build.gradle.kts:3: :feature:day must not depend on :core:data'

new_root
plugin=build-logic/src/main/kotlin/lowcalc.android.feature.gradle.kts
file "$plugin" 'dependencies {' '    "implementation"(project(":core:data"))' '}'
run_check module-boundaries
fails 'the feature convention' "$plugin:2: a feature must not depend on :core:data"

for package in android.util.Log androidx.annotation.IntRange; do
    new_root
    file "$domain/Model.kt" 'package demo' "import $package"
    run_check module-boundaries
    fails "import $package" "$domain/Model.kt:2: core/domain must not import ${package%%.*}"
done

# kotlin-rules.sh

new_root
# Accepted: the rules in comments and strings, operators that look alike,
# runBlocking in tests, and @Suppress with its reason.
file "$screen" \
    '/**' \
    ' * Never write name!!, GlobalScope or runBlocking { }, nor @Suppress("x").' \
    ' */' \
    '// name!! and @Suppress("x")' \
    'val a = "!! GlobalScope runBlocking @Suppress(\"x\") ${name} !!"' \
    'val b = """' \
    '    !! runBlocking ${count} !!' \
    '""" /* !! */' \
    'val c = x != y || x !== y || !done || !(!done) || x !in all || x !is String' \
    "val d = '!'" \
    'val e = runBlockingCount + GlobalScopeName' \
    'fun `waits!! runBlocking`() = Unit' \
    'import kotlin.Suppress' \
    'val words = listOf("Suppress", "(", "GlobalScope", "runBlocking")' \
    'val bang = "!"' \
    '!done' \
    'val i = !"!".isEmpty()' \
    '@Suppress("MagicNumber") // The bounds of the formula.' \
    'val f = 1' \
    '// The platform returns a raw list.' \
    '@Suppress("UNCHECKED_CAST")' \
    'val g = 2' \
    '/*' \
    ' * The generated name is not ours.' \
    ' */' \
    '@file:Suppress("ktlint:standard:filename")' \
    '    /** Kept for the framework. */' \
    '    @kotlin.Suppress("unused")' \
    'fun h(@Suppress("UNUSED_PARAMETER") /* Signature of the callback. */ unused: Int) = Unit'
for folder in test androidTest testDebug; do
    file "feature/day/src/$folder/kotlin/demo/DayTest.kt" \
        'fun t() = runBlocking { GlobalScope.launch { name!! } }'
done
run_check kotlin-rules
passes 'accepted Kotlin'

# <line>|<reason>|<code>, where \n separates lines.
while IFS='|' read -r line reason code; do
    new_root
    file "$screen" "$(printf '%b' "$code")"
    run_check kotlin-rules
    fails "'$code'" "$screen:$line: $reason"
done << 'EOF'
1|!!|val a = name!!
1|!!|val a = name!!.length
1|!!|val a = map[key]!!
1|!!|val a = load()!!
1|!!|val a = """say "hi"""" + name!!
1|!!|val a = """"quoted""""" + name!!
1|!!|val a = x!!!=y
1|!!|val a = x!!==y
1|!!|val a = "${name!!}"
1|!!|val a = "${names.first { it!!.isEmpty() }}"
1|!!|val a = "${"${name!!}"}"
3|!!|val a = """\n  // not a comment\n""" + name!!
2|!!|val a = load()\n    .name!!
1|GlobalScope|fun a() = GlobalScope.launch { }
1|GlobalScope|import kotlinx.coroutines.GlobalScope
1|GlobalScope|val a = kotlinx.coroutines.GlobalScope
1|runBlocking|fun a() = runBlocking { }
1|runBlocking|import kotlinx.coroutines.runBlocking
1|runBlocking|val a = "${runBlocking { 1 }}"
1|@Suppress without a reason|@Suppress("unused")\nval a = 1
1|@Suppress without a reason|@file:Suppress("unused")
1|@Suppress without a reason|@kotlin.Suppress("unused") val a = 1
3|@Suppress without a reason|// Too far.\n\n@Suppress("unused")\nval a = 1
3|@Suppress without a reason|// About a.\nval a = 1\n@Suppress("unused")\nval b = 2
2|@Suppress without a reason|val a = 1 // About a.\n@Suppress("unused")\nval b = 2
2|@Suppress without a reason|//\n@Suppress("unused")\nval a = 1
1|@Suppress without a reason|@Suppress("unused") // ----\nval a = 1
1|@Suppress without a reason|@Suppress("//not a comment")\nval a = 1
1|@Suppress without a reason|@Suppress("unused")\n// Below is too late.\nval a = 1
EOF

new_root
file "$screen" 'val a = x!!!=y'
run_check kotlin-rules
[ "$output" = "$screen:1: !!: handle the null" ] || report 'a run of ! should be reported once'

new_root
file app/build.gradle.kts '@Suppress("UnstableApiUsage")' 'val a = 1'
file feature/day/src/test/kotlin/demo/DayTest.kt 'val a = 1' '@Suppress("unused")' 'val b = 2'
run_check kotlin-rules
fails 'a build script' 'app/build.gradle.kts:1: @Suppress without a reason'
fails 'a test' 'DayTest.kt:2: @Suppress without a reason'

# All tree checks

new_root
for folder in build .gradle .git .claude/worktrees/x; do
    file "$folder/feature/day/src/main/kotlin/Bad.kt" 'val gap = 12.dp'
    sized "$folder/core/domain/Big.kt" 400
    file "$folder/core/domain/Model.kt" 'import android.util.Log' 'val a = name!!'
    file "$folder/feature/day/build.gradle.kts" 'implementation(project(":core:data"))'
done
for check in design-values file-sizes module-boundaries kotlin-rules; do
    run_check "$check"
    passes "$check on ignored folders"
done
root="$root/nowhere"
for check in design-values file-sizes module-boundaries kotlin-rules; do
    run_check "$check"
    fails "$check on a missing root" 'not a directory'
done

# scripts/check.sh, on fake checks, tests and Gradle

new_root
mkdir -p "$root/scripts"
cp "$repo/scripts/check.sh" "$root/scripts/check.sh"
file scripts/checks/one.sh 'echo ran one'
file scripts/checks/two.sh 'echo ran two'
file scripts/checks/commit-message.sh 'echo must not run; exit 1'
file scripts/tests/some-test.sh 'echo ran test'
file gradlew '#!/bin/sh' 'echo "gradle $*"'
chmod +x "$root/gradlew"
git -C "$root" init -q
check_sh() { run / "$shell" "$root/scripts/check.sh" "$@"; }

# runs <label> <what ran> <argument>...: check.sh succeeds and runs exactly this.
runs() {
    label=$1 expected=$2
    shift 2
    check_sh "$@"
    ran=$(printf '%s\n' "$output" | grep -v '^==' | tr '\n' ' ')
    [ "$status:$ran" = "0:$expected " ] || report "$label should run '$expected'"
}

scripts='ran one ran two ran test'
runs 'check.sh' "$scripts gradle spotlessCheck check"
runs 'check.sh all' "$scripts gradle spotlessCheck check" all
# "static" leaves out with -x exactly the tasks that "tests" runs.
runs 'check.sh static' "$scripts gradle spotlessCheck check -x test -x verifyRoborazziDebug" static
runs 'check.sh tests' 'gradle test verifyRoborazziDebug' tests

# usage <argument>...: refused before anything runs.
usage() {
    check_sh "$@"
    case $status:$output in
        '2:usage: sh scripts/check.sh [all|static|tests]') ;;
        *) report "check.sh $* should print its usage alone" ;;
    esac
}

usage lint
usage ''
usage static tests

file gradlew '#!/bin/sh' 'exit 3'
for mode in all static tests; do
    check_sh "$mode"
    [ "$status" -ne 0 ] || report "check.sh $mode should fail with Gradle"
done

file gradlew '#!/bin/sh' 'echo gradle ran'
file scripts/checks/one.sh 'echo one broke; exit 1'
file scripts/tests/some-test.sh 'echo test broke; exit 1'
check_sh
for text in 'one broke' 'ran two' 'test broke' 'failed: scripts/checks/one.sh scripts/tests/some-test.sh'; do
    fails 'check.sh with two broken scripts' "$text"
done
case $output in *'gradle ran'*) report 'check.sh should not run Gradle after a failed script' ;; esac

# The build rewrites the exported database schemas: check.sh compares them with git.
file scripts/checks/one.sh 'echo ran one'
file scripts/tests/some-test.sh 'echo ran test'
schema=core/data/schemas/demo.Database/1.json
# gradle_writes <path> <content>: a build that leaves this content there.
gradle_writes() { file gradlew '#!/bin/sh' "mkdir -p '${1%/*}'" "echo '$2' > '$1'"; }

file "$schema" 'version 1'
git -C "$root" add "$schema"
gradle_writes "$schema" 'version 1'
check_sh
[ "$status" -eq 0 ] || report 'check.sh should pass with a schema that the build leaves as it was'

gradle_writes "$schema" 'another version 1'
for mode in all static; do
    file "$schema" 'version 1'
    check_sh "$mode"
    fails "check.sh $mode with a schema rewritten by the build" "$schema"
done
# The schemas are compared by "static" alone, not by both halves.
file "$schema" 'version 1'
check_sh tests
[ "$status" -eq 0 ] || report 'check.sh tests should leave the schemas to static'

file "$schema" 'version 1'
gradle_writes "${schema%1.json}2.json" 'version 2'
check_sh
fails 'check.sh with an untracked schema' "${schema%1.json}2.json"

# A new version is accepted once staged, before it is committed.
git -C "$root" add core/data/schemas
check_sh
[ "$status" -eq 0 ] || report 'check.sh should pass with a new schema that is staged'

rm "$root/$schema"
file gradlew '#!/bin/sh' 'exit 0'
check_sh
fails 'check.sh with a schema deleted but not staged' "$schema"

# .githooks

for hook in commit-msg pre-commit pre-push; do
    status=0 output=''
    [ -x "$repo/.githooks/$hook" ] || report "$hook should be executable"
done

# push <ref lines>
push() {
    status=0
    output=$(printf '%b' "$1" | "$shell" "$repo/.githooks/pre-push" origin url 2>&1) || status=$?
}

for refs in 'refs/heads/x a refs/heads/main b\n' 'refs/heads/x a refs/heads/main b' \
    '(delete) 0 refs/heads/main b\n' \
    'refs/heads/a 1 refs/heads/a 2\nrefs/heads/main 3 refs/heads/main 4\nrefs/heads/b 5 refs/heads/b 6\n'; do
    push "$refs"
    fails "push of '$refs'" 'refs/heads/main'
done
for refs in '' 'refs/heads/main a refs/heads/topic b\n' '(delete) 0 refs/heads/old b\n' \
    'refs/heads/x a refs/heads/maintenance b\nrefs/tags/main c refs/tags/main d\n'; do
    push "$refs"
    passes "push of '$refs'"
done

new_root
file 'COMMIT MSG' 'feat: add stuff'
run / "$shell" "$repo/.githooks/commit-msg" "$root/COMMIT MSG"
passes 'commit-msg on a good message'
file 'COMMIT MSG' 'Add stuff'
run / "$shell" "$repo/.githooks/commit-msg" "$root/COMMIT MSG"
fails 'commit-msg on a bad message' 'not a Conventional Commits'

# commit-msg takes the comment string of git, which the template of the editor is written with.
new_root
git -C "$root" init -q
commit_msg() {
    printf '%b\n' "$1" > "$root/COMMIT MSG"
    run "$root" "$shell" "$repo/.githooks/commit-msg" "$root/COMMIT MSG"
}
for setting in 'commentChar ;' 'commentString //' 'commentChar auto'; do
    key=${setting% *}
    comment=${setting#* }
    [ "$comment" != auto ] || comment='#'
    git -C "$root" config "core.$key" "${setting#* }"
    commit_msg "feat: add stuff\n\n$comment Please enter the message.\n$comment\tnew file: a"
    passes "commit-msg with core.$setting"
    commit_msg "feat: add stuff\n$comment ------------------------ >8 ------------------------\ndiff --git a/x b/x"
    passes "commit-msg --verbose with core.$setting"
    commit_msg "feat: add stuff\n\nA body."
    fails "commit-msg on a body with core.$setting" 'commit-message:3: body'
    git -C "$root" config --unset "core.$key"
done
# What is not the comment string is part of the message, and the last setting wins.
git -C "$root" config core.commentChar '%'
git -C "$root" config core.commentString ';'
commit_msg 'feat: add stuff\n\n# A body.'
fails 'commit-msg on a # line when ; starts comments' 'commit-message:3: body'
commit_msg 'feat: add stuff\n; a comment'
passes 'commit-msg with the last comment setting'

# pre-commit checks what is staged, in a throwaway repository.
new_root
git -C "$root" init -q
mkdir "$root/scripts"
cp -R "$repo/.githooks" "$root/.githooks"
cp -R "$repo/scripts/checks" "$root/scripts/checks"
file "$screen" 'val gap = 12.dp'
sized "$domain/Big.kt" 301
file "$domain/Name.kt" 'val a = name!!'
module feature/day '    implementation(projects.core.data)'
git -C "$root" add -A
pre_commit() { run "$root" "$shell" .githooks/pre-commit; }

pre_commit
for text in "$screen:1: hard-coded dimension" "$domain/Big.kt:301:" 'must not depend on :core:data' \
    "$domain/Name.kt:1: !!"; do
    fails 'pre-commit on four violations' "$text"
done
# A fix that is not staged does not count.
file "$screen" 'val gap = LowCalcTheme.spacing.md'
rm "$root/$domain/Big.kt" "$root/$domain/Name.kt" "$root/feature/day/build.gradle.kts"
pre_commit
fails 'pre-commit before staging the fix' "$screen:1: hard-coded dimension"
git -C "$root" add -A
pre_commit
passes 'pre-commit once the fix is staged'
# Neither does an untracked file.
file feature/day/src/main/kotlin/demo/Draft.kt 'val gap = 12.dp'
pre_commit
passes 'pre-commit with an untracked draft'

if [ "$failed" -eq 0 ]; then
    echo 'all checks tests passed'
else
    printf '%s checks tests failed\n' "$failed"
    exit 1
fi
