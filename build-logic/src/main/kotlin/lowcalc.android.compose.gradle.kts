import com.android.build.api.dsl.CommonExtension

// Apply after the Android application or library convention.
plugins {
    id("org.jetbrains.kotlin.plugin.compose")
}

configure<CommonExtension> {
    buildFeatures.compose = true
}

dependencies {
    "implementation"(platform(libs.findLibrary("compose-bom").get()))
    // The Compose compiler refuses to compile a module without the runtime.
    "implementation"(libs.findLibrary("compose-runtime").get())
}
