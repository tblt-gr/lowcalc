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
}
