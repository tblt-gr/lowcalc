import com.android.build.api.dsl.CommonExtension

// Screenshot tests of a module. Apply after the Android application or library and Compose conventions.
plugins {
    id("io.github.takahirom.roborazzi")
}

configure<CommonExtension> {
    testOptions.unitTests.isIncludeAndroidResources = true
    // The capture settings are one source file, compiled with the unit tests of each module.
    sourceSets
        .getByName("test")
        .kotlin.directories
        .add(rootProject.file("build-logic/src/screenshotTest/kotlin").path)
}

roborazzi {
    // The reference images, tracked as inputs of the verification.
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

// A test names its image only: the folder above is written here alone.
tasks.withType<Test>().configureEach {
    systemProperty("roborazzi.record.filePathStrategy", "relativePathFromRoborazziContextOutputDirectory")
}

dependencies {
    "testImplementation"(libs.findLibrary("junit").get())
    "testImplementation"(libs.findLibrary("robolectric").get())
    "testImplementation"(libs.findLibrary("roborazzi").get())
    "testImplementation"(libs.findLibrary("roborazzi-compose").get())
}

tasks.named("check") {
    dependsOn("verifyRoborazziDebug")
}
