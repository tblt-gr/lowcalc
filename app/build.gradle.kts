plugins {
    id("lowcalc.android.application")
    id("lowcalc.android.compose")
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

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
    }
}

dependencies {
    implementation(libs.activity)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
