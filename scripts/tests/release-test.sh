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
# The repository names its commits with SHA-256.
sha=0123456789012345678901234567890123456789012345678901234567890123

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
    repos/o/r/commits/tags/*) file=commit ;;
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
GRADLE
    chmod +x "$fixture/gradlew"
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

# plan [tag] [commit]: as on a pushed tag.
plan() { run env EVENT=push TAG="${1-v0.1.0}" SHA="${2-$sha}" GH_REPO=o/r "$shell" "$fixture/scripts/ci/release.sh" plan; }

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

allowed=$(printf 'version=0.1.0\nprerelease=true')

# plan on a pushed tag

new_fixture
plan
gives 'a releasable tag' "$allowed"
echo '{"status": "behind"}' > "$FAKE_STATE/compare.json"
plan
gives 'an older commit of main' "$allowed"

new_fixture
sed 's/"0.1.0"/"1.0.0"/' "$fixture/app/build.gradle.kts" > "$fixture/build"
cp "$fixture/build" "$fixture/app/build.gradle.kts"
changelog '## [1.0.0]' '- First.'
plan v1.0.0
gives 'a stable version' "$(printf 'version=1.0.0\nprerelease=false')"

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

new_fixture
plan v0.1.0 0123456789012345678901234567890123456789
gives 'a SHA-1 commit id' "$allowed"

for commit in '' main 0123456 "${sha}0" "${sha%?}"; do
    new_fixture
    plan v0.1.0 "$commit"
    refuses "commit '$commit'" 'is not a commit id'
done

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
run env EVENT=pull_request TAG=v0.1.0 SHA=$sha GH_REPO=o/r "$shell" "$fixture/scripts/ci/release.sh" plan
refuses 'another event' 'unexpected event'

# plan on a manual run: nothing is asked to GitHub, nothing will be published.

new_fixture
run env EVENT=workflow_dispatch "$shell" "$fixture/scripts/ci/release.sh" plan
gives 'a dry run' "$allowed"
[ ! -s "$FAKE_STATE/calls" ] || report 'a dry run should not call GitHub'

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

# publish [prerelease]
publish() {
    run sh -c 'cd "$1" && shift && env "$@"' sh "$fixture/dist" \
        TAG=v0.1.0 PRERELEASE="${1-true}" GITHUB_SHA=$sha GH_REPO=o/r "$shell" -e -c "$step"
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

[ "$(grep -c 'contents: write' "$workflow")" -eq 1 ] && job publish | grep -q 'contents: write' ||
    report 'only the publishing job may write'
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
