#!/bin/sh
# Enforces the module dependencies of docs/architecture.md, and keeps Android
# out of core/domain.
#
# Usage: sh scripts/checks/module-boundaries.sh [root]
. "$(dirname -- "$0")/lib/common.sh"

feature_plugin=build-logic/src/main/kotlin/lowcalc.android.feature.gradle.kts
feature_dependencies=':core:domain :core:designsystem'

# dependencies <build file> <module> <name in messages> <allowed modules>
dependencies() {
    tokenize "$1"
    FILE=$1 MODULE=$2 NAME=$3 ALLOWED=$4 awk -F '\t' '
        { n++; line[n] = $1; kind[n] = $2; text[n] = $3 }

        function judge(i, target) {
            if (target !~ /^:/) target = ":" target
            if (target == ENVIRON["MODULE"]) return
            if (index(" " ENVIRON["ALLOWED"] " ", " " target " ")) return
            printf "%s:%d: %s must not depend on %s\n", ENVIRON["FILE"], line[i], ENVIRON["NAME"], target
        }

        END {
            for (i = 1; i <= n; i++) {
                if (kind[i] != "w") continue
                # project(":core:data") or project(path = ":core:data")
                if (text[i] == "project" && text[i + 1] == "(") {
                    j = i + 2
                    if (text[j] == "path" && text[j + 1] == "=") j += 2
                    if (kind[j] == "s") judge(i, text[j])
                }
                # projects.core.data
                if (text[i] == "projects" && text[i + 1] == "." && text[i - 1] != ".") {
                    target = ""
                    for (j = i + 1; text[j] == "." && kind[j + 1] == "w"; j += 2)
                        target = target ":" text[j + 1]
                    judge(i, target)
                }
            }
        }
    ' "$tmp/tokens" >> "$tmp/report"
}

find_files 'build.gradle.kts'
while IFS= read -r path; do
    case $path in
        build.gradle.kts | build-logic/* | app/build.gradle.kts) continue ;;
    esac
    module=:$(printf '%s' "${path%/build.gradle.kts}" | tr / :)
    case $module in
        :core:data) allowed=':core:domain' ;;
        :feature:*) allowed=$feature_dependencies ;;
        *) allowed='' ;;
    esac
    dependencies "$path" "$module" "$module" "$allowed"
done < "$tmp/files"

# What the convention plugin adds, every feature gets.
[ ! -f "$feature_plugin" ] ||
    dependencies "$feature_plugin" '' 'a feature' "$feature_dependencies"

find_files '*.kt'
while IFS= read -r path; do
    case $path in
        core/domain/*) ;;
        *) continue ;;
    esac
    tokenize "$path"
    FILE=$path awk -F '\t' '
        previous == "import" && $3 ~ /^androidx?$/ {
            printf "%s:%d: core/domain must not import %s\n", ENVIRON["FILE"], $1, $3
        }
        { previous = $3 }
    ' "$tmp/tokens" >> "$tmp/report"
done < "$tmp/files"
finish
