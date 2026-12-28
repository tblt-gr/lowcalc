plugins {
    id("lowcalc.jvm.library")
}

dependencies {
    // Repository contracts expose flows.
    api(libs.coroutines.core)

    testImplementation(libs.junit)
}
