plugins {
    id("lowcalc.android.feature")
    id("lowcalc.android.screenshot")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

dependencies {
    // The back handler of the form.
    implementation(libs.activity.compose)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.hilt.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel)
    ksp(libs.hilt.compiler)

    testImplementation(libs.compose.ui.test.junit4)
    // Declares the empty activity that hosts the screen in unit tests, without adding it to the app.
    testImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.coroutines.test)
}
