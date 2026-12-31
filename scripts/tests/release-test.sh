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
        -H) shift ;;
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
    repos/o/r/contents/app/build.gradle.kts\?ref=refs/tags/*)
        cat "$FAKE_STATE/source-${path##*/}" 2> /dev/null || { echo 'HTTP 404' >&2; exit 1; }
        exit 0
        ;;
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

# Made up: the certificate of no real key.
fingerprint=00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff

# A tree and a GitHub where v0.1.0 may be released.
new_fixture() {
    fixture=$(mktemp -d "$work/a fixture.XXXXXX")
    FAKE_STATE="$fixture/state"
    export FAKE_STATE
    mkdir -p "$FAKE_STATE" "$fixture/scripts/ci" "$fixture/app" "$fixture/config"
    echo "$fingerprint" > "$fixture/config/release-certificate.sha256"
    cp "$repo/scripts/ci/release.sh" "$fixture/scripts/ci/release.sh"
    gradle_file 2 > "$fixture/app/build.gradle.kts"
    changelog '## [Unreleased]' '' '- Next.' '' '## [0.1.0] - 2030-01-01' '' \
        '### Added' '' '- Four tabs.' '' '## [0.0.1]' '' '- Older.' '' \
        '[0.1.0]: https://example.org/v0.1.0'
    cat > "$fixture/gradlew" <<'GRADLE'
#!/bin/sh
echo "$*" >> "$FAKE_STATE/gradle"
[ ! -f "$FAKE_STATE/gradle-fails" ] || exit 1
case $1 in
    :app:assembleDebug) variant=debug apk=app-debug.apk ;;
    :app:assembleRelease) variant=release apk=app-release-unsigned.apk ;;
    *) exit 1 ;;
esac
mkdir -p "app/build/outputs/apk/$variant"
echo apk > "app/build/outputs/apk/$variant/$apk"
[ -f "$FAKE_STATE/no-metadata" ] || echo "{\"elements\": [{\"versionName\": \"$(cat "$FAKE_STATE/built")\"}]}" \
    > "app/build/outputs/apk/$variant/output-metadata.json"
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

# releases [tag]...: published releases, each of an app with versionCode 1.
releases() {
    printf '%s\n' "$@" | jq -R 'select(. != "")' | jq -s 'map({tag_name: ., draft: false})' > "$FAKE_STATE/releases.json"
    for released in "$@"; do
        released_code "$released" 1
    done
}

# draft <tag>: that release is a draft.
draft() {
    jq --arg tag "$1" 'map(if .tag_name == $tag then .draft = true else . end)' \
        "$FAKE_STATE/releases.json" > "$FAKE_STATE/drafts.json"
    mv "$FAKE_STATE/drafts.json" "$FAKE_STATE/releases.json"
}

# gradle_file <versionCode>: the build.gradle.kts of the app at 0.1.0.
gradle_file() {
    printf '%s\n' 'android {' '    defaultConfig {' "        versionCode = $1" \
        '        versionName = "0.1.0"' '    }' '}'
}

# released_code <tag> <versionCode>: what the build.gradle.kts of the tag says.
released_code() { gradle_file "$2" > "$FAKE_STATE/source-$1"; }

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

# allowed [version] [prerelease] [certificate]: the output of plan for the current
# fixture. A debug build is compared with no certificate.
allowed() {
    printf 'version=%s\nversion_code=2\nprerelease=%s\ncommit=%s\ncertificate=%s' \
        "${1-0.1.0}" "${2-true}" "$sha" "${3-}"
}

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
gives 'a stable version' "$(allowed 1.0.0 false "$fingerprint")"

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
gives 'a signed build of 0.2.0' "$(allowed 0.2.0 true "$fingerprint")"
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

# versionCode: greater than that of every published release.

new_fixture
releases v0.0.1
released_code v0.0.1 2
plan
refuses 'the versionCode of a release' 'versionCode 2 is not greater than the 2 of release v0.0.1'
released_code v0.0.1 3
plan
refuses 'a lower versionCode' 'versionCode 2 is not greater than the 3 of release v0.0.1'
releases v0.0.1 v0.0.2
released_code v0.0.2 5
plan
refuses 'a versionCode lower than an older page of releases' 'of release v0.0.2'
# Compared as numbers: 10 comes after 9.
releases v0.0.1
released_code v0.0.1 9
gradle_file 10 > "$fixture/app/build.gradle.kts"
plan
[ "$status" -eq 0 ] || report 'versionCode 10 should follow 9'
new_fixture
releases
plan
refuses 'an empty list of releases' 'no published release was listed'
new_fixture
rm "$FAKE_STATE/source-v0.0.1"
plan
refuses 'a release whose app cannot be read' 'could not read the app of release v0.0.1'
for code in '' name '"1"'; do
    new_fixture
    released_code v0.0.1 "$code"
    plan
    refuses "a release with versionCode '$code'" 'could not read the versionCode of release v0.0.1'
done
for code in '' name 0 01 "1
        versionCode = 1"; do
    new_fixture
    gradle_file "$code" > "$fixture/app/build.gradle.kts"
    plan
    refuses "an app with versionCode '$code'" 'versionCode'
done

# The expected certificate of a signed build.

# certificate_refused <label> <reason>: on a pushed tag and on a dry run.
certificate_refused() {
    plan v0.1.0 release
    refuses "a tag with $1" "$2"
    run env EVENT=workflow_dispatch VARIANT=release "$shell" "$fixture/scripts/ci/release.sh" plan
    refuses "a dry run with $1" "$2"
}
new_fixture
rm "$fixture/config/release-certificate.sha256"
certificate_refused 'no certificate file' 'config/release-certificate.sha256 is missing'
plan
gives 'a debug build without certificate file' "$(allowed)"
for text in '' 'not a fingerprint' "${fingerprint%?}" "${fingerprint}0" "${fingerprint%?}g" \
    "$fingerprint
$fingerprint" "SHA256: $fingerprint" '00:11:22'; do
    new_fixture
    printf '%s\n' "$text" > "$fixture/config/release-certificate.sha256"
    certificate_refused "the certificate file '$text'" 'must hold one SHA-256 fingerprint'
done
# As keytool prints it.
new_fixture
echo "$fingerprint" | tr a-f A-F | sed 's/../&:/g; s/:$//' > "$fixture/config/release-certificate.sha256"
plan v0.1.0 release
gives 'a certificate as keytool prints it' "$(allowed 0.1.0 true "$fingerprint")"

new_fixture
run env EVENT=pull_request TAG=v0.1.0 VARIANT=debug GH_REPO=o/r "$shell" "$fixture/scripts/ci/release.sh" plan
refuses 'another event' 'unexpected event'

# plan on a manual run: nothing is asked to GitHub, nothing will be published.

new_fixture
run env EVENT=workflow_dispatch VARIANT=debug "$shell" "$fixture/scripts/ci/release.sh" plan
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

# A signed build is packaged unsigned, under a name that cannot be published.
new_fixture
package 0.1.0 release
[ "$status" -eq 0 ] || report 'package of a release should succeed'
[ "$(cat "$FAKE_STATE/gradle")" = ':app:assembleRelease' ] || report 'package should build the release APK'
(cd "$fixture/build/release" && sha256sum -c lowcalc-v0.1.0-unsigned.apk.sha256) > /dev/null 2>&1 &&
    [ ! -e "$fixture/build/release/lowcalc-v0.1.0.apk" ] ||
    report 'a release should be packaged as an unsigned APK only'

# The signing and publishing steps of the workflow, run as they are written there.

# step_script <name>: the shell lines of the step of that name.
step_script() {
    awk -v name="      - name: $1" '
        $0 == name { step = 1; next }
        step && /^      - / { exit }
        step && /^        run: \|$/ { run = 1; next }
        run && /^          / { print substr($0, 11); next }
        run && /^$/ { print; next }
        run { exit }
    ' "$workflow"
}
sign_step=$(step_script 'Sign the APK')
publish_step=$(step_script 'Publish the release')
[ -n "$sign_step" ] || { echo 'FAIL no signing step found in release.yml'; exit 1; }
[ -n "$publish_step" ] || { echo 'FAIL no publishing step found in release.yml'; exit 1; }
build_tools=$(sed -n 's/^  BUILD_TOOLS: //p' "$workflow")
[ -n "$build_tools" ] || { echo 'FAIL release.yml does not set BUILD_TOOLS'; exit 1; }

# Made up: the secrets of no real key.
password='fake-password-of-the-tests'
keystore_base64=$(printf 'fake keystore' | base64)

# A downloaded artifact of the build job and build tools that answer from files.
new_signing() {
    new_fixture
    mkdir -p "$fixture/signing" "$fixture/runner" "$fixture/sdk/build-tools/$build_tools"
    echo apk > "$fixture/signing/lowcalc-v0.1.0-unsigned.apk"
    echo notes > "$fixture/signing/notes.md"
    unsigned_sha=$(sha256sum "$fixture/signing/lowcalc-v0.1.0-unsigned.apk" | cut -d ' ' -f 1)
    echo "package: name='io.github.tbltgr.lowcalc' versionCode='2' versionName='0.1.0' platformBuildVersionName='17'
application: label='LowCalc' icon=''" > "$FAKE_STATE/badging"
    echo "Signer #1 certificate DN: CN=LowCalc
Signer #1 certificate SHA-256 digest: $fingerprint
Signer #1 certificate SHA-1 digest: 0000000000000000000000000000000000000000" > "$FAKE_STATE/certificates"
    cat > "$fixture/sdk/build-tools/$build_tools/aapt2" <<'TOOL'
#!/bin/sh
echo "aapt2 $*" >> "$FAKE_STATE/tools"
[ ! -f "$FAKE_STATE/aapt2-fails" ] || exit 1
cat "$FAKE_STATE/badging"
TOOL
    cat > "$fixture/sdk/build-tools/$build_tools/zipalign" <<'TOOL'
#!/bin/sh
echo "zipalign $*" >> "$FAKE_STATE/tools"
case $1 in
    -c) [ ! -f "$FAKE_STATE/misaligned" ] ;;
    *) { cat "$5" && echo aligned; } > "$6" ;;
esac
TOOL
    cat > "$fixture/sdk/build-tools/$build_tools/apksigner" <<'TOOL'
#!/bin/sh
echo "apksigner $*" >> "$FAKE_STATE/tools"
command=$1
shift
if [ "$command" = verify ]; then
    for apk; do :; done
    grep -qx signed "$apk" || { echo 'DOES NOT VERIFY' >&2; exit 1; }
    cat "$FAKE_STATE/certificates"
    exit 0
fi
while [ "$#" -gt 1 ]; do
    case $1 in
        --ks) keystore=$2 ;;
        --ks-pass) pass=$2 ;;
        --out) out=$2 ;;
    esac
    shift 2
done
echo "$keystore" > "$FAKE_STATE/keystore-path"
[ "$(cat "$keystore")" = 'fake keystore' ] || { echo 'fake apksigner: wrong keystore' >&2; exit 1; }
[ "$pass" = env:LOWCALC_KEYSTORE_PASSWORD ] && [ -n "$LOWCALC_KEYSTORE_PASSWORD" ] ||
    { echo 'fake apksigner: the password should come from the environment' >&2; exit 1; }
[ ! -f "$FAKE_STATE/sign-fails" ] || exit 1
if [ -f "$FAKE_STATE/sign-does-nothing" ]; then
    cp "$1" "$out"
else
    { cat "$1" && echo signed; } > "$out"
fi
TOOL
    chmod +x "$fixture/sdk/build-tools/$build_tools/"*
    : > "$FAKE_STATE/tools"
    : > "$fixture/output"
}

# sign [NAME=value]...: the step, with what the workflow gives it.
sign() {
    run sh -c 'cd "$1" && shift && env "$@"' sh "$fixture/signing" \
        VERSION=0.1.0 VERSION_CODE=2 UNSIGNED_SHA256="$unsigned_sha" CERTIFICATE="$fingerprint" \
        LOWCALC_KEYSTORE_BASE64="$keystore_base64" LOWCALC_KEYSTORE_PASSWORD="$password" \
        ANDROID_HOME="$fixture/sdk" BUILD_TOOLS="$build_tools" JAVA_HOME_21_X64= \
        RUNNER_TEMP="$fixture/runner" GITHUB_OUTPUT="$fixture/output" "$@" \
        "$shell" -e -c "$sign_step"
}

# nothing_left <label>: no keystore and no working file outlives the step.
nothing_left() {
    [ -z "$(ls -A "$fixture/runner")" ] || report "$1 should leave no keystore"
}

# silent <label> <secret>...: no secret was printed or passed to a tool.
silent() {
    label=$1
    shift
    for secret; do
        ! printf '%s\n%s\n' "$output" "$errors" | cat - "$FAKE_STATE/tools" | grep -qF -- "$secret" ||
            report "$label should not show a secret"
    done
}

new_signing
sign
[ "$status" -eq 0 ] || report 'signing should succeed'
signed=$fixture/signing/release/lowcalc-v0.1.0.apk
[ "$(cat "$signed")" = "$(printf 'apk\naligned\nsigned')" ] ||
    report 'the APK should be aligned, then signed'
(cd "$fixture/signing/release" && sha256sum -c lowcalc-v0.1.0.apk.sha256) > /dev/null 2>&1 ||
    report 'the signed APK should match its SHA-256 file'
[ "$(cat "$fixture/output")" = "sha256=$(sha256sum "$signed" | cut -d ' ' -f 1)" ] ||
    report 'the checksum of the signed APK should be an output of the job'
[ "$(cat "$fixture/signing/release/notes.md")" = notes ] || report 'the notes should follow the APK'
[ "$(cd "$fixture/signing/release" && echo *)" = 'lowcalc-v0.1.0.apk lowcalc-v0.1.0.apk.sha256 notes.md' ] ||
    report 'only the signed APK, its checksum and the notes should be handed over'
grep -q '^zipalign -P 16 -f 4 ' "$FAKE_STATE/tools" && grep -q '^zipalign -c -P 16 4 ' "$FAKE_STATE/tools" ||
    report 'the APK should be aligned for 16 KB pages, and checked after signing'
grep -q '^apksigner sign .*--v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false ' \
    "$FAKE_STATE/tools" || report 'the APK should be signed with the schemes v2 and v3'
[ -s "$FAKE_STATE/keystore-path" ] && [ ! -e "$(cat "$FAKE_STATE/keystore-path")" ] ||
    report 'the keystore should be removed'
nothing_left 'signing'
silent 'signing' "$password" "$keystore_base64" 'fake keystore'

# signing_refused <label> <reason> [NAME=value]...: nothing to publish comes out.
signing_refused() {
    label=$1 reason=$2
    shift 2
    sign "$@"
    case $status:$errors in
        0:*) report "$label should be refused" ;;
        *"release: "*"$reason"*) ;;
        *) report "$label should be refused with '$reason'" ;;
    esac
    [ ! -s "$fixture/output" ] && [ ! -e "$fixture/signing/release" ] ||
        report "$label should hand nothing over"
    nothing_left "$label"
    silent "$label" "$password" "$keystore_base64"
}

new_signing
signing_refused 'no keystore secret' 'LOWCALC_KEYSTORE_BASE64 is empty' LOWCALC_KEYSTORE_BASE64=
signing_refused 'no password secret' 'LOWCALC_KEYSTORE_PASSWORD is empty' LOWCALC_KEYSTORE_PASSWORD=
signing_refused 'a secret that is not base64' 'is not base64' LOWCALC_KEYSTORE_BASE64='%%%'
signing_refused 'no expected certificate' 'no expected certificate' CERTIFICATE=
signing_refused 'another certificate' 'not the certificate of config/release-certificate.sha256' \
    CERTIFICATE=ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff
signing_refused 'no checksum of the built APK' 'is not the APK that was built' UNSIGNED_SHA256=
echo changed > "$fixture/signing/lowcalc-v0.1.0-unsigned.apk"
signing_refused 'a replaced APK' 'is not the APK that was built'

new_signing
: > "$FAKE_STATE/certificates"
signing_refused 'an answer without certificate' 'apksigner showed no certificate'
new_signing
echo 'Signer #2 certificate SHA-256 digest: ffff' >> "$FAKE_STATE/certificates"
signing_refused 'a second signer' 'not the certificate'
new_signing
touch "$FAKE_STATE/sign-does-nothing"
signing_refused 'an APK left unsigned' 'does not verify'
new_signing
touch "$FAKE_STATE/sign-fails"
signing_refused 'a failed signing' 'apksigner could not sign'
new_signing
touch "$FAKE_STATE/misaligned"
signing_refused 'a signed APK no longer aligned' 'not aligned'
new_signing
touch "$FAKE_STATE/aapt2-fails"
signing_refused 'an APK that cannot be read' 'could not read'
for change in "s/lowcalc'/lowcalc.debug'/" "s/versionCode='2'/versionCode='3'/" \
    "s/versionName='0.1.0'/versionName='0.1.01'/"; do
    new_signing
    sed -i "$change" "$FAKE_STATE/badging"
    signing_refused "badging changed by $change" 'is not version 0.1.0 (2) of io.github.tbltgr.lowcalc'
done
new_signing
echo application-debuggable >> "$FAKE_STATE/badging"
signing_refused 'a debuggable APK' 'is debuggable'
new_signing
rm "$fixture/sdk/build-tools/$build_tools/apksigner"
signing_refused 'a runner without apksigner' "no apksigner in build-tools $build_tools"

# publish [prerelease] [GITHUB_SHA] [SHA256] [VERSION_CODE]
publish() {
    run sh -c 'cd "$1" && shift && env "$@"' sh "$fixture/dist" \
        TAG=v0.1.0 PRERELEASE="${1-true}" COMMIT="$sha" GITHUB_SHA="${2-$sha}" GH_REPO=o/r \
        SHA256="${3-$signed_sha}" VERSION_CODE="${4-2}" \
        "$shell" -e -c "$publish_step"
}

new_publication() {
    new_fixture
    mkdir "$fixture/dist"
    echo apk > "$fixture/dist/lowcalc-v0.1.0.apk"
    (cd "$fixture/dist" && sha256sum lowcalc-v0.1.0.apk > lowcalc-v0.1.0.apk.sha256)
    signed_sha=$(cut -d ' ' -f 1 "$fixture/dist/lowcalc-v0.1.0.apk.sha256")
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

# Only the bytes the sign job verified: an artifact replaced on the way, even
# with its own SHA-256 file, is not them.
new_publication
echo unsigned > "$fixture/dist/lowcalc-v0.1.0.apk"
(cd "$fixture/dist" && sha256sum lowcalc-v0.1.0.apk > lowcalc-v0.1.0.apk.sha256)
publish
not_published 'an APK that the sign job did not sign'
new_publication
publish true "$sha" ''
not_published 'an APK without the checksum of the sign job'
new_publication
mv "$fixture/dist/lowcalc-v0.1.0.apk" "$fixture/dist/lowcalc-v0.1.0-unsigned.apk"
publish
not_published 'an unsigned APK alone'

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

# The versionCode again: an approval or a re-run may come after a later release,
# and plan does not run again.

# publish_refused <label> <reason>
publish_refused() {
    publish
    not_published "$1"
    case $errors in
        *"release: "*"$2"*) ;;
        *) report "$1 should be refused with '$2'" ;;
    esac
}

new_publication
releases v0.0.1 v0.1.0
draft v0.1.0
publish_refused 'a draft of the same tag' 'a release or a draft already exists for v0.1.0'
new_publication
releases v0.0.1 v0.2.0
released_code v0.2.0 3
publish_refused 'a later release since the plan' 'versionCode 2 is not greater than the 3 of release v0.2.0'
released_code v0.2.0 2
publish_refused 'the versionCode of a release' 'versionCode 2 is not greater than the 2 of release v0.2.0'
# A draft was never published.
draft v0.2.0
publish
[ "$status" -eq 0 ] && [ -n "$(created)" ] || report 'the draft of another version should not count'
new_publication
releases
publish_refused 'an empty list of releases' 'no published release was listed'
new_publication
draft v0.0.1
publish_refused 'a list of drafts only' 'no published release was listed'
new_publication
rm "$FAKE_STATE/source-v0.0.1"
publish_refused 'a release whose app cannot be read' 'could not read the app of release v0.0.1'
for code in '' name "1
        versionCode = 1"; do
    new_publication
    released_code v0.0.1 "$code"
    publish_refused "a release with versionCode '$code'" 'could not read the versionCode of release v0.0.1'
done
for code in '' name; do
    new_publication
    publish true "$sha" "$signed_sha" "$code"
    not_published "a build with versionCode '$code'"
done

# What the run summary says about the APK to be signed.
summary_step=$(step_script 'Show what is left to sign')
[ -n "$summary_step" ] || report 'release.yml should show in the summary what is left to sign'
new_fixture
: > "$fixture/summary"
run env VERSION=0.1.0 VERSION_CODE=2 COMMIT="$sha" SHA256="$fingerprint" \
    GITHUB_STEP_SUMMARY="$fixture/summary" "$shell" -e -c "$summary_step"
[ "$status" -eq 0 ] && [ "$(cat "$fixture/summary")" = "### Unsigned APK

- version: 0.1.0
- versionCode: 2
- commit: $sha
- SHA-256: $fingerprint" ] || report 'the summary should show version, versionCode, commit and SHA-256'

# The same signing step with the real tools and a throwaway key, when the SDK is
# here. On GitHub it must be: a runner image without these tools fails CI, not
# first a release.

sdk=${ANDROID_HOME:-}
tools=$sdk/build-tools/$build_tools
android_jar=$sdk/platforms/android-37.1/android.jar
if [ -n "$sdk" ] && [ -x "$tools/apksigner" ] && [ -x "$tools/zipalign" ] && [ -x "$tools/aapt2" ] &&
    [ -f "$android_jar" ] && command -v keytool > /dev/null && command -v jar > /dev/null; then
    new_signing
    real=$work/real
    mkdir -p "$real/lib/arm64-v8a"
    # Alias and password as CONTRIBUTING.md has them made, one for store and key.
    printf '%s\n%s\n' "$password" "$password" | keytool -genkeypair -keystore "$real/key" \
        -alias lowcalc -keyalg RSA -keysize 2048 -validity 1 -dname CN=Throwaway > /dev/null 2>&1
    real_fingerprint=$(printf '%s\n' "$password" |
        keytool -list -v -keystore "$real/key" -alias lowcalc 2> /dev/null |
        sed -n 's/^.*SHA256: //p' | tr -d : | tr A-F a-f)
    # apk <file> [debuggable]: a small APK with a stored native library.
    apk() {
        printf '%s\n' \
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.github.tbltgr.lowcalc">' \
            '<uses-sdk android:minSdkVersion="28" android:targetSdkVersion="37" />' \
            "<application android:hasCode=\"false\" android:debuggable=\"${2-false}\" />" \
            '</manifest>' > "$real/AndroidManifest.xml"
        "$tools/aapt2" link -o "$1" --manifest "$real/AndroidManifest.xml" -I "$android_jar" \
            --version-code 2 --version-name 0.1.0
        echo library > "$real/lib/arm64-v8a/libfake.so"
        (cd "$real" && jar --update --no-compress --file "$1" lib/arm64-v8a/libfake.so)
    }
    # sign_real <certificate>
    sign_real() {
        unsigned_sha=$(sha256sum "$fixture/signing/lowcalc-v0.1.0-unsigned.apk" | cut -d ' ' -f 1)
        sign ANDROID_HOME="$sdk" CERTIFICATE="$1" \
            LOWCALC_KEYSTORE_BASE64="$(base64 -w0 "$real/key")"
    }
    apk "$fixture/signing/lowcalc-v0.1.0-unsigned.apk"
    signed=$fixture/signing/release/lowcalc-v0.1.0.apk
    ! "$tools/zipalign" -c -P 16 4 "$fixture/signing/lowcalc-v0.1.0-unsigned.apk" > /dev/null 2>&1 ||
        report 'the real APK should start misaligned'
    ! "$tools/apksigner" verify "$fixture/signing/lowcalc-v0.1.0-unsigned.apk" > /dev/null 2>&1 ||
        report 'the real APK should start unsigned'
    sign_real "$fingerprint"
    [ "$status" -ne 0 ] && [ ! -e "$fixture/signing/release" ] ||
        report 'the real tools should refuse another certificate'
    sign_real "$real_fingerprint"
    [ "$status" -eq 0 ] || report 'signing with the real tools should succeed'
    "$tools/zipalign" -c -P 16 4 "$signed" > /dev/null 2>&1 ||
        report 'the signed APK should be aligned for 16 KB pages'
    schemes=$("$tools/apksigner" verify --verbose --min-sdk-version 24 "$signed" 2> /dev/null |
        sed -n 's/^Verified using \(v[0-9.]*\) scheme.*: true$/\1/p' | tr '\n' ' ')
    [ "$schemes" = 'v2 v3 ' ] || report "the APK should carry the schemes v2 and v3, not '$schemes'"
    nothing_left 'signing with the real tools'

    new_signing
    apk "$fixture/signing/lowcalc-v0.1.0-unsigned.apk" true
    sign_real "$real_fingerprint"
    [ "$status" -ne 0 ] && [ ! -e "$fixture/signing/release" ] ||
        report 'the real tools should show a debuggable APK'
    rm -rf "$real"
elif [ "${GITHUB_ACTIONS:-}" = true ]; then
    failed=$((failed + 1))
    echo "FAIL the runner has no build-tools $build_tools or platform android-37.1 to sign with"
else
    echo "skipped: real signing, without build-tools $build_tools in ANDROID_HOME"
fi

# Guard rails of the workflow.

# The whole workflow, but its comments, the versions of the actions and the two
# scripts run above, compared line by line: what starts it, who gets which right
# and secret, on which runner, every step and every file handed over. A change of
# the workflow is made here too.
outline() {
    awk '
        script && /[^ ]/ && !/^          / { script = 0 }
        script || /^[ \t]*(#|$)/ { next }
        /^      - name: / { tested = /: (Sign the APK|Publish the release)$/ }
        /^  [a-z]/ { tested = 0 }
        { sub(/@[0-9a-f]+ # v[0-9.]+$/, "@PINNED"); print }
        tested && /^        run: \|$/ { script = 1 }
    ' "$workflow"
}
cat > "$work/expected-outline" <<'OUTLINE'
name: Release
on:
  push:
    tags: ["v*"]
  workflow_dispatch:
permissions:
  contents: read
concurrency:
  group: release-${{ github.ref }}
  cancel-in-progress: false
env:
  VARIANT: release
  BUILD_TOOLS: 36.0.0
jobs:
  build:
    runs-on: ubuntu-26.04
    timeout-minutes: 30
    permissions:
      contents: read
      checks: read
    outputs:
      version: ${{ steps.plan.outputs.version }}
      version_code: ${{ steps.plan.outputs.version_code }}
      prerelease: ${{ steps.plan.outputs.prerelease }}
      commit: ${{ steps.plan.outputs.commit }}
      certificate: ${{ steps.plan.outputs.certificate }}
      sha256: ${{ steps.package.outputs.sha256 }}
    steps:
      - uses: actions/checkout@PINNED
        with:
          persist-credentials: false
      - name: Refuse a tag that must not be released
        id: plan
        env:
          GH_TOKEN: ${{ github.token }}
          GH_REPO: ${{ github.repository }}
          EVENT: ${{ github.event_name }}
        run: |
          plan=$(TAG="$GITHUB_REF_NAME" sh scripts/ci/release.sh plan)
          printf '%s\n' "$plan" | tee -a "$GITHUB_OUTPUT"
      - name: Write the notes
        env:
          EVENT: ${{ github.event_name }}
          VERSION: ${{ steps.plan.outputs.version }}
        run: |
          sh scripts/ci/release.sh notes "$VERSION"
          cat build/release/notes.md >> "$GITHUB_STEP_SUMMARY"
      - uses: actions/setup-java@PINNED
        with:
          distribution: temurin
          java-version: 21
      - uses: gradle/actions/setup-gradle@PINNED
        with:
          cache-provider: basic
          cache-disabled: true
      - name: Build the APK
        id: package
        env:
          VERSION: ${{ steps.plan.outputs.version }}
        run: |
          sh scripts/ci/release.sh package "$VERSION"
          echo "sha256=$(cut -d ' ' -f 1 build/release/*.apk.sha256)" >> "$GITHUB_OUTPUT"
      - name: Show what is left to sign
        env:
          VERSION: ${{ steps.plan.outputs.version }}
          VERSION_CODE: ${{ steps.plan.outputs.version_code }}
          COMMIT: ${{ steps.plan.outputs.commit }}
          SHA256: ${{ steps.package.outputs.sha256 }}
        run: |
          printf '%s\n' '### Unsigned APK' '' "- version: $VERSION" "- versionCode: $VERSION_CODE" \
              "- commit: $COMMIT" "- SHA-256: $SHA256" >> "$GITHUB_STEP_SUMMARY"
      - uses: actions/upload-artifact@PINNED
        with:
          name: lowcalc-unsigned
          path: build/release/
          retention-days: 14
          if-no-files-found: error
          overwrite: true
  sign:
    if: (github.event_name == 'push' && github.ref_type == 'tag') || (github.event_name == 'workflow_dispatch' && github.ref == 'refs/heads/main')
    needs: build
    runs-on: ubuntu-26.04
    timeout-minutes: 10
    environment: release
    permissions: {}
    outputs:
      sha256: ${{ steps.sign.outputs.sha256 }}
    steps:
      - uses: actions/download-artifact@PINNED
        with:
          name: lowcalc-unsigned
      - name: Sign the APK
        id: sign
        env:
          LOWCALC_KEYSTORE_BASE64: ${{ secrets.LOWCALC_KEYSTORE_BASE64 }}
          LOWCALC_KEYSTORE_PASSWORD: ${{ secrets.LOWCALC_KEYSTORE_PASSWORD }}
          VERSION: ${{ needs.build.outputs.version }}
          VERSION_CODE: ${{ needs.build.outputs.version_code }}
          CERTIFICATE: ${{ needs.build.outputs.certificate }}
          UNSIGNED_SHA256: ${{ needs.build.outputs.sha256 }}
        run: |
      - uses: actions/upload-artifact@PINNED
        with:
          name: lowcalc-release
          path: release/
          retention-days: 14
          if-no-files-found: error
          overwrite: true
  publish:
    if: github.event_name == 'push' && github.ref_type == 'tag'
    needs: [build, sign]
    runs-on: ubuntu-26.04
    timeout-minutes: 10
    permissions:
      contents: write
    steps:
      - uses: actions/download-artifact@PINNED
        with:
          name: lowcalc-release
      - name: Publish the release
        env:
          GH_TOKEN: ${{ github.token }}
          GH_REPO: ${{ github.repository }}
          TAG: ${{ github.ref_name }}
          PRERELEASE: ${{ needs.build.outputs.prerelease }}
          COMMIT: ${{ needs.build.outputs.commit }}
          VERSION_CODE: ${{ needs.build.outputs.version_code }}
          SHA256: ${{ needs.sign.outputs.sha256 }}
        run: |
OUTLINE
outline > "$work/outline"
if ! diff "$work/expected-outline" "$work/outline" > "$work/outline-diff"; then
    failed=$((failed + 1))
    echo 'FAIL release.yml is not the workflow expected (<), but has (>):'
    sed 's/^/     /' "$work/outline-diff"
fi
# The two scripts left out of the outline.
! printf '%s\n' "$sign_step" | grep -q -e '^set -[a-z]*x' -e 'set -o xtrace' ||
    report 'the signing step should not trace its commands'
! printf '%s\n%s\n' "$sign_step" "$publish_step" | grep -qiE 'gradlew|scripts/' ||
    report 'the signing and publishing steps should run no Gradle and no project code'
unpinned=$(grep 'uses:' "$workflow" | grep -v 'uses: [^@]*@[0-9a-f]\{40\} # v' || true)
[ -z "$unpinned" ] || report "actions not pinned: $unpinned"
# Expressions belong to "env" and "with", never to a shell line.
interpolated=$(awk '
    /^ *(- )?run: \|$/ { block = index($0, "run:"); next }
    block && /[^ ]/ && match($0, /^ */) && RLENGTH < block { block = 0 }
    (block || /^ *(- )?run: [^|]/) && /\$\{\{/
' "$workflow")
[ -z "$interpolated" ] || report "expressions in a shell line: $interpolated"

# Only the administrator may create, move or delete a release tag.
jq -e '.target == "tag" and .enforcement == "active"
    and .conditions.ref_name == {include: ["refs/tags/v*"], exclude: []}
    and ([.rules[].type] | sort) == ["creation", "deletion", "update"]
    and .bypass_actors == [{actor_id: 5, actor_type: "RepositoryRole", bypass_mode: "always"}]' \
    "$repo/.github/rulesets/release-tags.json" > /dev/null 2>&1 ||
    report 'the ruleset of the release tags should leave them to the administrator'

if [ "$failed" -eq 0 ]; then
    echo 'all release tests passed'
else
    printf '%s release tests failed\n' "$failed"
    exit 1
fi
