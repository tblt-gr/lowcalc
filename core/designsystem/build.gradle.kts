plugins {
    id("lowcalc.android.library")
    id("lowcalc.android.compose")
}

android {
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    // The theme exposes colours, text styles, shapes and easings to the screens.
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
    implementation(libs.compose.material3)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.activity.compose)
    // Declares the empty activity that hosts the theme in unit tests, without adding it to the app.
    testImplementation(libs.compose.ui.test.manifest)
}
