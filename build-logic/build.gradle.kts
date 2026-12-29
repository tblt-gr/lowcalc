plugins {
    `kotlin-dsl`
}

kotlin {
    jvmToolchain(
        libs.versions.jdk
            .get()
            .toInt(),
    )
    compilerOptions.allWarningsAsErrors = true
}

dependencies {
    implementation(libs.android.gradlePlugin)
    implementation(libs.compose.compiler.gradlePlugin)
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.roborazzi.gradlePlugin)

    // These reach the plugin classpath of every build script that loads a plugin from here.
    constraints {
        libs.bundles.patched.build.get().forEach {
            implementation(it) { because("patches a known vulnerability in a library of the build tools") }
        }
    }
}
