plugins {
    id("com.android.library")
}

configureAndroid()

android {
    // :core:data gets io.github.tbltgr.lowcalc.core.data
    namespace = "io.github.tbltgr.lowcalc" + path.replace(':', '.')
    lint.targetSdk = libs.number("android-targetSdk")
    testOptions.targetSdk = libs.number("android-targetSdk")
}
