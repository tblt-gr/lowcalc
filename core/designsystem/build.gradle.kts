plugins {
    id("lowcalc.android.library")
    id("lowcalc.android.compose")
    id("lowcalc.android.screenshot")
}

dependencies {
    // The theme exposes colours, text styles, shapes and easings to the screens.
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
    // SnackbarHostState is in the signature of the undo message.
    api(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.activity.compose)
    testImplementation(libs.compose.ui.test.junit4)
    // Declares the empty activity that hosts the theme in unit tests, without adding it to the app.
    testImplementation(libs.compose.ui.test.manifest)
}
