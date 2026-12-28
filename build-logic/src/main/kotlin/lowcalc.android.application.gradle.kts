plugins {
    id("com.android.application")
}

configureAndroid()

android {
    defaultConfig.targetSdk = libs.number("android-targetSdk")
}
