plugins {
    id("lowcalc.android.library")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room3)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

// A test imports the example of this document: a change to it must run the tests again.
tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("docs/food-import.md")).withPathSensitivity(PathSensitivity.RELATIVE)
}

android {
    testOptions.unitTests.isIncludeAndroidResources = true
    // MigrationTestHelper reads the exported schemas from the assets of the unit tests.
    sourceSets
        .getByName("test")
        .assets.directories
        .add("schemas")
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.hilt.android)
    implementation(libs.okhttp)
    implementation(libs.room3.runtime)
    implementation(libs.serialization.json)
    implementation(libs.sqlite.bundled)
    ksp(libs.hilt.compiler)
    ksp(libs.room3.compiler)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.room3.testing)
    // The native SQLite of the host: the Android artifact only has those of the phones.
    testImplementation(libs.sqlite.bundled.jvm)
    testImplementation(libs.turbine)
}
