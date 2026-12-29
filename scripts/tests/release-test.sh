#!/bin/sh
# Tests for scripts/ci/release.sh and .github/workflows/release.yml. A fake gh at
# the front of PATH answers from files, so nothing here ever reaches GitHub.
set -eu

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
workflow=$repo/.github/workflows/release.yml
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
trap 'exit 1' INT TERM
shell=${SHELL_UNDER_TEST:-sh}
failed=0
# Throwaway repositories, apart from this one and from the settings of its user.
# A hook that runs these tests must not lend its repository to them.
unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE
GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1
GIT_AUTHOR_NAME=Test GIT_AUTHOR_EMAIL=test@example.org
GIT_COMMITTER_NAME=Test GIT_COMMITTER_EMAIL=test@example.org
export GIT_CONFIG_GLOBAL GIT_CONFIG_NOSYSTEM GIT_AUTHOR_NAME GIT_AUTHOR_EMAIL \
    GIT_COMMITTER_NAME GIT_COMMITTER_EMAIL

command -v jq > /dev/null || {
    echo 'jq is required: the fake gh uses it to apply --jq' >&2
    exit 1
}

mkdir "$work/bin"
cat > "$work/bin/gh" <<'FAKE'
#!/bin/sh
# State lives in $FAKE_STATE: calls and one JSON file per endpoint. A missing
# file is a failed request.
set -eu
printf '%s' "$*" | tr '\n' ' ' >> "$FAKE_STATE/calls"
echo >> "$FAKE_STATE/calls"

if [ "$1 $2" = 'release create' ]; then
    exit 0
fi
[ "$1" = api ] || { echo "fake gh: unexpected command: $*" >&2; exit 1; }
shift
path='' expression=. paginate=false
while [ "$#" -gt 0 ]; do
    case $1 in
        --jq) expression=$2 && shift ;;
        --paginate) paginate=true ;;
        -*) echo "fake gh: unexpected option: $1" >&2 && exit 1 ;;
        *) path=$1 ;;
    esac
    shift
done
case $path in
    repos/o/r/compare/main...*) file=compare ;;
    repos/o/r/commits/refs/tags/*) file=commit ;;
    repos/o/r/commits/*/check-runs\?*check_name=CI%20gate*) file=checks ;;
    repos/o/r/releases\?*) file=releases ;;
    *) echo "fake gh: unexpected path: $path" >&2 && exit 1 ;;
esac
[ -f "$FAKE_STATE/$file.json" ] || { echo 'HTTP 502' >&2; exit 1; }
# Without --paginate only the first page is read, here of one item.
if [ "$file" = releases ] && ! "$paginate"; then
    jq -c '.[:1]' "$FAKE_STATE/$file.json" | jq -r "$expression"
else
    jq -r "$expression" "$FAKE_STATE/$file.json"
fi
FAKE
chmod +x "$work/bin/gh"
PATH="$work/bin:$PATH"
GH_CONFIG_DIR="$work/no-gh-config"
export PATH GH_CONFIG_DIR

# A tree and a GitHub where v0.1.0 may be released.
new_fixture() {
    fixture=$(mktemp -d "$work/a fixture.XXXXXX")
    FAKE_STATE="$fixture/state"
    export FAKE_STATE
    mkdir -p "$FAKE_STATE" "$fixture/scripts/ci" "$fixture/app"
    cp "$repo/scripts/ci/release.sh" "$fixture/scripts/ci/release.sh"
    printf '%s\n' 'android {' '    defaultConfig {' '        versionCode = 1' \
        '        versionName = "0.1.0"' '    }' '}' > "$fixture/app/build.gradle.kts"
    changelog '## [Unreleased]' '' '- Next.' '' '## [0.1.0] - 2030-01-01' '' \
        '### Added' '' '- Four tabs.' '' '## [0.0.1]' '' '- Older.' '' \
        '[0.1.0]: https://example.org/v0.1.0'
    cat > "$fixture/gradlew" <<'GRADLE'
#!/bin/sh
echo "$*" >> "$FAKE_STATE/gradle"
[ ! -f "$FAKE_STATE/gradle-fails" ] || exit 1
mkdir -p app/build/outputs/apk/debug
echo apk > app/build/outputs/apk/debug/app-debug.apk
[ -f "$FAKE_STATE/no-metadata" ] || echo "{\"elements\": [{\"versionName\": \"$(cat "$FAKE_STATE/built")\"}]}" \
    > app/build/outputs/apk/debug/output-metadata.json
GRADLE
    chmod +x "$fixture/gradlew"
    echo 0.1.0 > "$FAKE_STATE/built"
    git -C "$fixture" init -q
    git -C "$fixture" commit -q --allow-empty -m 'chore: fixture'
    sha=$(git -C "$fixture" rev-parse HEAD)
    echo '{"status": "identical"}' > "$FAKE_STATE/compare.json"
    check_runs '["completed", "success", "github-actions"]'
    releases v0.0.1
    echo "{\"sha\": \"$sha\"}" > "$FAKE_STATE/commit.json"
    : > "$FAKE_STATE/calls"
}

changelog() { printf '%s\n' "$@" > "$fixture/CHANGELOG.md"; }

# check_runs <[status, conclusion, app]>...
check_runs() {
    printf '%s\n' "$@" | jq -s '{check_runs: map(
        {status: .[0], conclusion: .[1], app: {slug: .[2]}})}' > "$FAKE_STATE/checks.json"
}

# releases <tag>...
releases() {
    printf '%s\n' "$@" | jq -R . | jq -s 'map({tag_name: .})' > "$FAKE_STATE/releases.json"
}

# run <command>...: sets $status, $output (stdout) and $errors.
run() {
    status=0
    output=$("$@" 2> "$work/errors") || status=$?
    errors=$(cat "$work/errors")
}

release() { "$shell" "$fixture/scripts/ci/release.sh" "$@"; }

# plan [tag] [variant]: as on a pushed tag, checked out.
plan() {
    run env EVENT=push TAG="${1-v0.1.0}" VARIANT="${2-debug}" GH_REPO=o/r \
        "$shell" "$fixture/scripts/ci/release.sh" plan
}

report() {
    failed=$((failed + 1))
    printf 'FAIL %s: status %s\n' "$1" "$status"
    printf '%s\n%s\n' "$output" "$errors" | sed 's/^/     /'
}

# gives <label> <expected stdout>
gives() {
    [ "$status" -eq 0 ] && [ "$output" = "$2" ] || report "$1 should give '$2'"
}

# refuses <label> <text of the reason>: nothing on stdout, so no job output.
refuses() {
    case $status:$output:$errors in
        1::*"release: "*"$2"*) ;;
        *) report "$1 should be refused with '$2'" ;;
    esac
}

# allowed [version] [prerelease]: the output of plan for the current fixture.
allowed() { printf 'version=%s\nprerelease=%s\ncommit=%s' "${1-0.1.0}" "${2-true}" "$sha"; }

# plan on a pushed tag

new_fixture
plan
gives 'a releasable tag' "$(allowed)"
echo '{"status": "behind"}' > "$FAKE_STATE/compare.json"
plan
gives 'an older commit of main' "$(allowed)"

# app_at <version>: the fixture app and changelog at that version.
app_at() {
    sed "s/\"0.1.0\"/\"$1\"/" "$fixture/app/build.gradle.kts" > "$fixture/build"
    cp "$fixture/build" "$fixture/app/build.gradle.kts"
    changelog "## [$1]" '- First.'
}

new_fixture
app_at 1.0.0
plan v1.0.0 release
gives 'a stable version' "$(allowed 1.0.0 false)"

# The shared debug key signs the 0.1 test builds only.
new_fixture
app_at 0.1.1
plan v0.1.1 debug
gives 'a later 0.1 test build' "$(allowed 0.1.1)"
for version in 0.2.0 0.10.0 1.0.0; do
    new_fixture
    app_at "$version"
    plan "v$version" debug
    refuses "a debug build of $version" \
        "version $version must not be published with the shared debug key, which is for 0.1.x only"
done
new_fixture
app_at 0.2.0
plan v0.2.0 release
gives 'a signed build of 0.2.0' "$(allowed 0.2.0)"
plan v0.2.0 nightly
refuses 'a tag with an unknown variant' 'unknown variant'

# no_variant <label>: stopped by the shell itself, whose message and status vary.
no_variant() {
    case $errors in
        *VARIANT*) [ "$status" -ne 0 ] && [ -z "$output" ] || report "$1 should be refused" ;;
        *) report "$1 should be refused for VARIANT" ;;
    esac
}
plan v0.2.0 ''
no_variant 'a tag with an empty variant'
run env EVENT=push TAG=v0.2.0 GH_REPO=o/r sh -c 'unset VARIANT && exec "$@"' sh \
    "$shell" "$fixture/scripts/ci/release.sh" plan
no_variant 'a tag without variant'

for tag in '' v1 v0.1 0.1.0 v0.1.0-rc1 v0.1.0.1 v00.1.0 v0.01.0 'v0.1.0 ' vx.y.z \
    "$(printf 'v0.1.0\nv0.1.0')" 'v0.1.0;id'; do
    new_fixture
    plan "$tag"
    refuses "tag '$tag'" 'is not vX.Y.Z'
done

new_fixture
plan v0.2.0
refuses 'a tag that differs from the app' 'versionName of the app is 0.1.0'

for line in '' 'versionName = name' "versionName = \"0.1.0\"
        versionName = \"0.1.0\"" 'versionName = "0.1.0-beta"'; do
    new_fixture
    printf '%s\n' "        $line" > "$fixture/app/build.gradle.kts"
    plan
    refuses "versionName line '$line'" 'versionName'
done

new_fixture
changelog '## [Unreleased]' '- Next.' '## [0.1.00]' '- Other.'
plan
refuses 'a version without changelog section' 'CHANGELOG.md has no section for 0.1.0'
changelog '## [0.1.0]' '' '### Added' '' '## [0.0.1]' '- Older.'
plan
refuses 'an empty changelog section' 'CHANGELOG.md has no section for 0.1.0'
rm "$fixture/CHANGELOG.md"
plan
refuses 'a missing changelog' 'CHANGELOG.md has no section for 0.1.0'

# The commit is the one checked out, whatever the event names: with an annotated
# or signed tag, GITHUB_SHA may be the tag object.
new_fixture
git -C "$fixture" tag -a -m 'v0.1.0' v0.1.0
object=$(git -C "$fixture" rev-parse v0.1.0)
[ "$object" != "$sha" ] || report 'the fixture tag should be annotated'
run env EVENT=push TAG=v0.1.0 VARIANT=debug GITHUB_SHA="$object" GH_REPO=o/r "$shell" "$fixture/scripts/ci/release.sh" plan
gives 'an annotated tag' "$(allowed)"
grep -q "compare/main...$sha " "$FAKE_STATE/calls" && ! grep -q "$object" "$FAKE_STATE/calls" ||
    report 'the checks should be about the commit, not the tag object'

new_fixture
rm -rf "$fixture/.git"
git -C "$fixture" init -q
plan
refuses 'a tree without commit' 'could not read the commit'

for answer in '{"status": "ahead"}' '{"status": "diverged"}' '{}'; do
    new_fixture
    echo "$answer" > "$FAKE_STATE/compare.json"
    plan
    refuses "comparison $answer" 'is not on main'
done
new_fixture
rm "$FAKE_STATE/compare.json"
plan
refuses 'a failed comparison' 'could not compare'

new_fixture
echo '{"check_runs": []}' > "$FAKE_STATE/checks.json"
plan
refuses 'a commit without CI gate' 'CI gate did not run'
check_runs '["completed", "success", "another-app"]'
plan
refuses 'a CI gate of another app' 'CI gate did not run'
for state in '"completed", "failure"' '"completed", "cancelled"' '"completed", "skipped"' \
    '"in_progress", null' '"queued", null'; do
    check_runs "[$state, \"github-actions\"]"
    plan
    refuses "CI gate $state" 'CI gate is not green'
done
check_runs '["completed", "success", "github-actions"]' '["completed", "failure", "github-actions"]'
plan
refuses 'one green and one red CI gate' 'CI gate is not green'
rm "$FAKE_STATE/checks.json"
plan
refuses 'a failed check listing' 'could not read the checks'

new_fixture
releases v0.0.1 v0.1.0
plan
refuses 'a released tag' 'a release already exists for v0.1.0'
rm "$FAKE_STATE/releases.json"
plan
refuses 'a failed release listing' 'could not list the releases'

new_fixture
run env EVENT=pull_request TAG=v0.1.0 GH_REPO=o/r "$shell" "$fixture/scripts/ci/release.sh" plan
refuses 'another event' 'unexpected event'

# plan on a manual run: nothing is asked to GitHub, nothing will be published.

new_fixture
run env EVENT=workflow_dispatch "$shell" "$fixture/scripts/ci/release.sh" plan
gives 'a dry run' "$(allowed)"
[ ! -s "$FAKE_STATE/calls" ] || report 'a dry run should not call GitHub'
# It publishes nothing, so it can try a version before its signing exists.
app_at 0.2.0
run env EVENT=workflow_dispatch VARIANT=debug "$shell" "$fixture/scripts/ci/release.sh" plan
gives 'a dry run of a debug build of 0.2.0' "$(allowed 0.2.0)"

# notes

# notes <version> <event> [variant]
notes() { run env EVENT="$2" VARIANT="${3-debug}" "$shell" "$fixture/scripts/ci/release.sh" notes "$1"; }

warning='> **Test version.** This is a debug build signed with a shared, public key. Do not put real data in it, and uninstall it before installing the next, signed version.'
section=$(printf '### Added\n\n- Four tabs.')

new_fixture
notes 0.1.0 push
gives 'the notes of a test build' "$(printf '%s\n\n%s' "$warning" "$section")"
[ "$(cat "$fixture/build/release/notes.md")" = "$output" ] || report 'the notes file should match'
notes 0.1.0 push release
gives 'the notes of a signed build' "$section"
notes 0.0.1 push release
gives 'the last section, without link definitions' '- Older.'
changelog '## [0.1.0]' '```' '## Not a section' '```' '[Breaking]: the theme resets.' \
    '[1]: see below.' '- Last.' '[0.1.0]: <https://example.org/v0.1.0>' 'Not notes.'
notes 0.1.0 push release
gives 'notes with lines that look like an end' "$(printf '%s\n' '```' '## Not a section' '```' \
    '[Breaking]: the theme resets.' '[1]: see below.' '- Last.')"
new_fixture
notes 0.2.0 push
refuses 'notes of an unknown version' 'CHANGELOG.md has no section for 0.2.0'
notes 0.2.0 workflow_dispatch release
gives 'dry run notes before the section exists' \
    "$(printf '_Dry run: CHANGELOG.md has no section for 0.2.0 yet, "Unreleased" is shown._\n\n- Next.')"
notes 0.1.0 push nightly
refuses 'an unknown variant' 'unknown variant'

# package

# package <version> [variant]
package() { run env VARIANT="${2-debug}" "$shell" "$fixture/scripts/ci/release.sh" package "$1"; }

new_fixture
package 0.1.0
[ "$status" -eq 0 ] || report 'package should succeed'
[ "$(cat "$FAKE_STATE/gradle")" = ':app:assembleDebug' ] || report 'package should build the debug APK'
(cd "$fixture/build/release" && sha256sum -c lowcalc-v0.1.0.apk.sha256) > /dev/null 2>&1 ||
    report 'the APK should match its SHA-256 file'
grep -q '  lowcalc-v0.1.0.apk$' "$fixture/build/release/lowcalc-v0.1.0.apk.sha256" ||
    report 'the SHA-256 file should name the APK without folder'

# An APK left by an earlier build is never packaged.
touch "$FAKE_STATE/gradle-fails"
package 0.1.0
[ "$status" -ne 0 ] && [ ! -e "$fixture/build/release/lowcalc-v0.1.0.apk" ] ||
    report 'a failed build should leave no APK'

# The APK says its own version, which the build could set otherwise.
new_fixture
echo 0.1.0-debug > "$FAKE_STATE/built"
package 0.1.0
refuses 'an APK with another version' "the APK has versionName '0.1.0-debug', not 0.1.0"
[ ! -e "$fixture/build/release/lowcalc-v0.1.0.apk" ] || report 'a refused APK should not be kept'
new_fixture
package 0.1.0
touch "$FAKE_STATE/no-metadata"
package 0.1.0
refuses 'an APK without metadata' 'could not read the versionName of the APK'

new_fixture
package 0.1.0 nightly
refuses 'packaging an unknown variant' 'unknown variant'

# The publishing step of the workflow, run as it is written there.

step=$(awk '
    /^      - name: Publish the release$/ { step = 1; next }
    step && /^        run: \|$/ { run = 1; next }
    run && /^          / { print substr($0, 11); next }
    run && /^$/ { print; next }
    run { exit }
' "$workflow")
[ -n "$step" ] || { echo 'FAIL no publishing step found in release.yml'; exit 1; }

# publish [prerelease] [GITHUB_SHA]
publish() {
    run sh -c 'cd "$1" && shift && env "$@"' sh "$fixture/dist" \
        TAG=v0.1.0 PRERELEASE="${1-true}" COMMIT="$sha" GITHUB_SHA="${2-$sha}" GH_REPO=o/r \
        "$shell" -e -c "$step"
}

new_publication() {
    new_fixture
    mkdir "$fixture/dist"
    echo apk > "$fixture/dist/lowcalc-v0.1.0.apk"
    (cd "$fixture/dist" && sha256sum lowcalc-v0.1.0.apk > lowcalc-v0.1.0.apk.sha256)
    echo notes > "$fixture/dist/notes.md"
}

created() { grep '^release create ' "$FAKE_STATE/calls" || true; }

# not_published <label>
not_published() {
    [ "$status" -ne 0 ] && [ -z "$(created)" ] || report "$1 should not publish"
}

for prerelease in true false; do
    new_publication
    publish "$prerelease"
    expected="release create v0.1.0 lowcalc-v0.1.0.apk lowcalc-v0.1.0.apk.sha256 --verify-tag --title v0.1.0 --notes-file notes.md --prerelease=$prerelease"
    [ "$status" -eq 0 ] && [ "$(created)" = "$expected" ] || report "publishing with prerelease=$prerelease"
done

# With an annotated tag, the event may name the tag object: the commit that was
# built is what counts.
new_publication
publish true 9999999999999999999999999999999999999999
[ "$status" -eq 0 ] && [ -n "$(created)" ] || report 'publishing an annotated tag'

new_publication
echo changed > "$fixture/dist/lowcalc-v0.1.0.apk"
publish
not_published 'an APK that does not match its checksum'

new_publication
echo '{"sha": "9999999999999999999999999999999999999999"}' > "$FAKE_STATE/commit.json"
publish
not_published 'a tag that moved'

new_publication
releases v0.0.1 v0.1.0
publish
not_published 'a release or draft that already exists'

for answer in commit releases; do
    new_publication
    rm "$FAKE_STATE/$answer.json"
    publish
    not_published "a failed request for $answer"
done

# Guard rails of the workflow.

# job <name>: the lines of one job.
job() {
    awk -v name="  $1:" '$0 == name { on = 1; next } on && /^  [a-z-]+:$/ { exit } on' "$workflow"
}

[ "$(job publish | grep '^    if:')" = "    if: github.event_name == 'push' && github.ref_type == 'tag'" ] ||
    report 'only a pushed tag may reach the publishing job'
granted=$(grep -E 'write-all|: write *$' "$workflow" || true)
[ "$granted" = '      contents: write' ] && job publish | grep -qx '      contents: write' &&
    [ "$(awk '/^permissions:$/ { getline; print }' "$workflow")" = '  contents: read' ] ||
    report 'only the publishing job may write'
[ "$(grep -c 'actions/checkout@' "$workflow")" -eq "$(grep -c 'persist-credentials: false$' "$workflow")" ] ||
    report 'no checkout should keep the token'
# artifact <action>: the artifact name given to it.
artifact() {
    awk -v action="actions/$1-artifact@" '
        /^      - / { step = 0 }
        index($0, action) { step = 1 }
        step && /^          name: / { print $2 }
    ' "$workflow"
}
[ -n "$(artifact upload)" ] && [ "$(artifact upload)" = "$(artifact download)" ] ||
    report 'publish should download the artifact that build uploads'
# Set once for the whole workflow: a job or a step must not override it.
grep -q '^  VARIANT: debug$' "$workflow" && [ "$(grep -c 'VARIANT:' "$workflow")" -eq 1 ] ||
    report 'every step of the workflow, plan included, should get the same VARIANT'
grep -q '^          COMMIT: ${{ needs.build.outputs.commit }}$' "$workflow" &&
    grep -q '^      commit: ${{ steps.plan.outputs.commit }}$' "$workflow" ||
    report 'publish should compare the tag with the commit that was built'
! job publish | grep -q -e 'actions/checkout' -e gradle -e 'scripts/' ||
    report 'the publishing job should run no Gradle and no project code'
unpinned=$(grep 'uses:' "$workflow" | grep -v 'uses: [^@]*@[0-9a-f]\{40\} # v' || true)
[ -z "$unpinned" ] || report "actions not pinned: $unpinned"
# Expressions belong to "env" and "with", never to a shell line.
interpolated=$(awk '
    /^ *(- )?run: \|$/ { block = index($0, "run:"); next }
    block && /[^ ]/ && match($0, /^ */) && RLENGTH < block { block = 0 }
    (block || /^ *(- )?run: [^|]/) && /\$\{\{/
' "$workflow")
[ -z "$interpolated" ] || report "expressions in a shell line: $interpolated"

if [ "$failed" -eq 0 ]; then
    echo 'all release tests passed'
else
    printf '%s release tests failed\n' "$failed"
    exit 1
fi
