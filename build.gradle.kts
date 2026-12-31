// Declared here so that every module loads each plugin, at one version, from the same classpath.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room3) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
    // Loads build-logic here too, so that its version constraints cover the plugins above.
    id("lowcalc.jvm.library") apply false
}

val ktlintVersion = libs.versions.ktlint.get()
val composeRules =
    libs.ktlint.compose.rules
        .get()
        .toString()

// Build output and the worktrees under .claude are not ours to format.
fun sources(pattern: String) =
    fileTree(rootDir) {
        include(pattern)
        exclude("**/build/**", "**/.gradle/**", "**/.claude/**")
    }

spotless {
    kotlin {
        target(sources("**/*.kt"))
        ktlint(ktlintVersion).customRuleSets(listOf(composeRules))
    }
    kotlinGradle {
        target(sources("**/*.gradle.kts"))
        ktlint(ktlintVersion).customRuleSets(listOf(composeRules))
    }
}
