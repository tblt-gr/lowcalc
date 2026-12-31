#!/bin/sh
# Everything the build job of .github/workflows/release.yml decides and builds.
# It never writes to GitHub and never sees the signing key: the sign job runs
# none of this.
#
# Usage:
#   EVENT=push TAG=<tag> VARIANT=<debug|release> GH_REPO=<owner/repo> \
#       sh scripts/ci/release.sh plan
#   EVENT=workflow_dispatch VARIANT=<debug|release> sh scripts/ci/release.sh plan
#   EVENT=<event> VARIANT=<debug|release> sh scripts/ci/release.sh notes <version>
#   VARIANT=<debug|release> sh scripts/ci/release.sh package <version>
#
# plan prints "version=", "version_code=", "prerelease=", "commit=" and
# "certificate=" for GITHUB_OUTPUT, after refusing a pushed tag that must not be
# released. The commit is the one checked out, which is what gets built. The
# certificate is the one a release must be signed with, empty for a debug build.
# A dry run (workflow_dispatch) takes the version of the app and checks nothing
# about tags, as it publishes nothing. notes and package write into
# build/release/; package leaves a release unsigned.
set -eu
export LC_ALL=C

CDPATH='' cd -- "$(dirname -- "$0")/../.."
out=build/release
certificate_file=config/release-certificate.sha256
number='(0|[1-9][0-9]*)'
semver="$number\\.$number\\.$number"

refuse() {
    printf 'release: %s\n' "$*" >&2
    exit 1
}

# matches <text> <pattern>: the whole text, on one line.
matches() {
    case $1 in
        *'
'*) return 1 ;;
    esac
    printf '%s\n' "$1" | grep -Eqx -- "$2"
}

# The versionName of the app, which must be written once, as a literal.
app_version() {
    lines=$(grep -E '^[[:space:]]*versionName[[:space:]=]' app/build.gradle.kts || true)
    value=$(printf '%s\n' "$lines" |
        sed -n 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"\([^"]*\)"[[:space:]]*$/\1/p')
    matches "$value" "$semver" ||
        refuse 'app/build.gradle.kts must set versionName once, as "X.Y.Z"'
    printf '%s\n' "$value"
}

# version_code: the versionCode of the build.gradle.kts on stdin, if it is
# written once, as a number.
version_code() {
    value=$(sed -n 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*\([^[:space:]]*\)[[:space:]]*$/\1/p')
    matches "$value" '[1-9][0-9]{0,9}' && printf '%s\n' "$value"
}

app_version_code() {
    version_code < app/build.gradle.kts ||
        refuse 'app/build.gradle.kts must set versionCode once, as a number'
}

# The SHA-256 of the signing certificate, from a file that holds it on one line,
# with or without the colons of keytool. Printed as apksigner writes it.
certificate() {
    [ -f "$certificate_file" ] || refuse "$certificate_file is missing"
    value=$(cat "$certificate_file")
    matches "$value" '[0-9A-Fa-f]{64}|([0-9A-Fa-f]{2}:){31}[0-9A-Fa-f]{2}' ||
        refuse "$certificate_file must hold one SHA-256 fingerprint"
    printf '%s\n' "$value" | tr -d : | tr A-F a-f
}

# section <name>: the lines under "## [name]" in the changelog, without the
# surrounding blank lines. Fails if they hold nothing but headings.
section() {
    [ -f CHANGELOG.md ] || return 1
    awk -v heading="## [$1]" '
        { sub(/\r$/, "") }
        found && (/^## \[/ || /^\[[^]]*\]:[ \t]*<?https?:\/\//) { exit }
        !found { found = index($0, heading) == 1; next }
        /^[ \t]*$/ { if (started) blank = blank "\n"; next }
        {
            printf "%s%s\n", blank, $0
            blank = ""
            started = 1
            if ($0 !~ /^#/) content = 1
        }
        END { exit !content }
    ' CHANGELOG.md
}

check_variant() {
    case ${VARIANT:?} in
        debug | release) ;;
        *) refuse "unknown variant '$VARIANT'" ;;
    esac
}

# The commit checked out. Not GITHUB_SHA, which for an annotated or signed tag
# could name the tag object.
head_commit() {
    git rev-parse --verify --quiet 'HEAD^{commit}' || refuse 'could not read the commit checked out'
}

# check_tag: everything that must hold before a pushed tag is built. A request
# that fails or answers something unexpected refuses, like a wrong answer.
check_tag() {
    : "${GH_REPO:?}"
    matches "${TAG?}" "v$semver" || refuse "tag '$TAG' is not vX.Y.Z"
    app=$(app_version)
    [ "$TAG" = "v$app" ] || refuse "tag $TAG, but versionName of the app is $app"
    case $VARIANT:$app in
        debug:0.1.*) ;;
        debug:*) refuse "version $app must not be published with the shared debug key, which is for 0.1.x only" ;;
    esac
    section "$app" > /dev/null || refuse "CHANGELOG.md has no section for $app"
    commit=$(head_commit)

    position=$(gh api "repos/$GH_REPO/compare/main...$commit" --jq .status) ||
        refuse "could not compare $commit with main"
    case $position in
        identical | behind) ;;
        *) refuse "commit $commit is not on main" ;;
    esac

    # Only the runs of GitHub Actions count: another app could use the same name.
    runs=$(gh api "repos/$GH_REPO/commits/$commit/check-runs?check_name=CI%20gate&filter=latest&per_page=100" \
        --jq '.check_runs[] | select(.app.slug == "github-actions") | "\(.status) \(.conclusion)"') ||
        refuse "could not read the checks of $commit"
    [ -n "$runs" ] || refuse "CI gate did not run on $commit"
    ! printf '%s\n' "$runs" | grep -qvx 'completed success' ||
        refuse "CI gate is not green on $commit"

    released=$(gh api "repos/$GH_REPO/releases?per_page=100" --paginate --jq '.[].tag_name') ||
        refuse 'could not list the releases'
    # v0.1.0 is published: an empty list is a wrong answer.
    [ -n "$released" ] || refuse 'no published release was listed'
    ! printf '%s\n' "$released" | grep -qxF -- "$TAG" ||
        refuse "a release already exists for $TAG"

    # Android refuses an update whose versionCode is not greater. The one of a
    # release is read at its tag, which only the administrator can move.
    code=$(app_version_code)
    for tag in $released; do
        gradle=$(gh api -H 'Accept: application/vnd.github.raw+json' \
            "repos/$GH_REPO/contents/app/build.gradle.kts?ref=refs/tags/$tag") ||
            refuse "could not read the app of release $tag"
        other=$(printf '%s\n' "$gradle" | version_code) ||
            refuse "could not read the versionCode of release $tag"
        [ "$code" -gt "$other" ] ||
            refuse "versionCode $code is not greater than the $other of release $tag"
    done
}

plan() {
    check_variant
    case ${EVENT:?} in
        push) check_tag ;;
        workflow_dispatch) ;;
        *) refuse "unexpected event '$EVENT'" ;;
    esac
    commit=$(head_commit)
    version=$(app_version)
    code=$(app_version_code)
    case $version in
        0.*) prerelease=true ;;
        *) prerelease=false ;;
    esac
    # Read before Gradle runs, so that nothing in the build can choose it.
    expected=''
    if [ "$VARIANT" = release ]; then
        expected=$(certificate)
    fi
    printf 'version=%s\nversion_code=%s\nprerelease=%s\ncommit=%s\ncertificate=%s\n' \
        "$version" "$code" "$prerelease" "$commit" "$expected"
}

# notes <version>: the text of the release, also printed.
notes() {
    check_variant
    if ! text=$(section "$1"); then
        [ "${EVENT:?}" = workflow_dispatch ] || refuse "CHANGELOG.md has no section for $1"
        text=$(printf '_Dry run: CHANGELOG.md has no section for %s yet, "Unreleased" is shown._\n\n%s' \
            "$1" "$(section Unreleased || true)")
    fi
    mkdir -p "$out"
    {
        if [ "$VARIANT" = debug ]; then
            printf '%s %s\n\n' '> **Test version.** This is a debug build signed with a shared, public key.' \
                'Do not put real data in it, and uninstall it before installing the next, signed version.'
        fi
        printf '%s\n' "$text"
    } > "$out/notes.md"
    cat "$out/notes.md"
}

# package <version>: build the APK, check that it says that version, name it and
# record its checksum. A release is left unsigned, under a name that says so.
package() {
    check_variant
    case $VARIANT in
        debug) task=assembleDebug built_name=app-debug.apk name=lowcalc-v$1.apk ;;
        release) task=assembleRelease built_name=app-release-unsigned.apk name=lowcalc-v$1-unsigned.apk ;;
    esac
    apk=app/build/outputs/apk/$VARIANT/$built_name
    metadata=app/build/outputs/apk/$VARIANT/output-metadata.json
    # Nothing left by an earlier build can be published.
    rm -f "$apk" "$metadata" "$out/$name" "$out/$name.sha256"
    ./gradlew ":app:$task"
    built=$(jq -r '.elements[].versionName' "$metadata") ||
        refuse 'could not read the versionName of the APK'
    [ "$built" = "$1" ] || refuse "the APK has versionName '$built', not $1"
    mkdir -p "$out"
    cp "$apk" "$out/$name"
    (cd "$out" && sha256sum "$name" > "$name.sha256")
}

case $#:${1-} in
    1:plan) plan ;;
    2:notes) notes "$2" ;;
    2:package) package "$2" ;;
    *)
        echo 'usage: release.sh plan | notes <version> | package <version>' >&2
        exit 2
        ;;
esac
