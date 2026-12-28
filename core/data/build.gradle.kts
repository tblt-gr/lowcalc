plugins {
    id("lowcalc.android.library")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room3)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

android {
    testOptions.unitTests.isIncludeAndroidResources = true
    // MigrationTestHelper reads the exported schemas from the assets. Unit tests only get those of the
    // tested variant, so they also ship in debug builds, never in a release.
    sourceSets
        .getByName("debug")
        .assets.directories
        .add("schemas")
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.hilt.android)
    implementation(libs.room3.runtime)
    implementation(libs.sqlite.framework)
    ksp(libs.hilt.compiler)
    ksp(libs.room3.compiler)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.room3.testing)
    testImplementation(libs.turbine)
}
