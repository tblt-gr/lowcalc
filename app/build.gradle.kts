import java.time.Duration

plugins {
    id("lowcalc.android.application")
    id("lowcalc.android.compose")
    id("lowcalc.android.screenshot")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "io.github.tbltgr.lowcalc"

    defaultConfig {
        applicationId = "io.github.tbltgr.lowcalc"
        versionCode = 1
        versionName = "0.1.0"
    }

    // Shared on purpose, so that local and CI builds can update each other.
    signingConfigs.named("debug") {
        storeFile = rootProject.file("config/debug.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }

    // The settings screen shows the version, which only this module knows.
    buildFeatures.buildConfig = true

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
    }
}

// Compose has one dispatcher for the whole process. An activity started without the Compose test
// rule would wait for ever on a frame that an earlier test class asked for and never got.
tasks.withType<Test>().configureEach {
    forkEvery = 1
    // A frame that never comes would otherwise hang the build instead of failing it.
    timeout = Duration.ofMinutes(10)
}

dependencies {
    constraints {
        implementation(libs.patched.guava.android)
    }
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:domain"))
    implementation(project(":feature:day"))
    implementation(project(":feature:foods"))
    implementation(project(":feature:meals"))
    implementation(project(":feature:settings"))
    implementation(libs.activity.compose)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.core.splashscreen)
    implementation(libs.hilt.android)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.navigation.compose)
    // Renders the previews. The debug manifest removes its activity, which Lint has to find here.
    debugImplementation(libs.compose.ui.tooling)
    ksp(libs.hilt.compiler)

    testImplementation(libs.compose.ui.test.junit4)
    // The native SQLite of the host: the Android artifact only has those of the phones.
    testImplementation(libs.sqlite.bundled.jvm)
}
