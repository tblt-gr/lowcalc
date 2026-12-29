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

val references = layout.projectDirectory.dir("src/test/screenshots")

roborazzi {
    // The reference images, tracked as inputs of the verification.
    outputDir.set(references)
}

tasks.withType<Test>().configureEach {
    // A test names its image only: the folder above is written here alone.
    systemProperty("roborazzi.record.filePathStrategy", "relativePathFromRoborazziContextOutputDirectory")

    // The plugin keeps a copy of the reference images as an output of the tests, and writes it back
    // into their folder when the tests are not run. Two things keep a removed image from coming back:
    // the copy starts empty, and the images are an input when recording too. The folder of the copy is
    // internal to the plugin: check it again at each Roborazzi update.
    inputs.files(references).withPropertyName("references").withPathSensitivity(PathSensitivity.RELATIVE)
    val copy = layout.buildDirectory.dir("intermediates/roborazzi")
    doFirst { copy.get().asFile.deleteRecursively() }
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
