#!/bin/sh
# Everything the build job of .github/workflows/release.yml decides and builds.
# It never writes to GitHub.
#
# Usage:
#   EVENT=push TAG=<tag> VARIANT=<debug|release> GH_REPO=<owner/repo> \
#       sh scripts/ci/release.sh plan
#   EVENT=workflow_dispatch sh scripts/ci/release.sh plan
#   EVENT=<event> VARIANT=<debug|release> sh scripts/ci/release.sh notes <version>
#   VARIANT=<debug|release> sh scripts/ci/release.sh package <version>
#
# plan prints "version=", "prerelease=" and "commit=" for GITHUB_OUTPUT, after
# refusing a pushed tag that must not be released. The commit is the one checked
# out, which is what gets built. A dry run (workflow_dispatch) takes the
# version of the app and checks nothing else, as it publishes nothing. notes and
# package write into build/release/.
set -eu
export LC_ALL=C

CDPATH='' cd -- "$(dirname -- "$0")/../.."
out=build/release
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
    check_variant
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
    ! printf '%s\n' "$released" | grep -qxF -- "$TAG" ||
        refuse "a release already exists for $TAG"
}

plan() {
    case ${EVENT:?} in
        push) check_tag ;;
        workflow_dispatch) ;;
        *) refuse "unexpected event '$EVENT'" ;;
    esac
    commit=$(head_commit)
    version=$(app_version)
    case $version in
        0.*) prerelease=true ;;
        *) prerelease=false ;;
    esac
    printf 'version=%s\nprerelease=%s\ncommit=%s\n' "$version" "$prerelease" "$commit"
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
# record its checksum.
package() {
    check_variant
    apk=app/build/outputs/apk/$VARIANT/app-$VARIANT.apk
    metadata=app/build/outputs/apk/$VARIANT/output-metadata.json
    name=lowcalc-v$1.apk
    # Nothing left by an earlier build can be published.
    rm -f "$apk" "$metadata" "$out/$name" "$out/$name.sha256"
    case $VARIANT in
        debug) ./gradlew :app:assembleDebug ;;
        release) ./gradlew :app:assembleRelease ;;
    esac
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
