plugins {
    id("lowcalc.android.feature")
    id("lowcalc.android.screenshot")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

dependencies {
    constraints {
        implementation(libs.patched.guava.android) {
            because("CameraX and Media3 bring a vulnerable Guava: GitHub alert 8")
        }
    }
    // The back handler of the form and the permission of the camera.
    implementation(libs.activity.compose)
    // The scanner: see docs/adr/0003-barcode-scanner.md.
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.zxing.cpp)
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
