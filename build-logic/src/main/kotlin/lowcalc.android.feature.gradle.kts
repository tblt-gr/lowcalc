plugins {
    id("lowcalc.android.library")
    id("lowcalc.android.compose")
}

dependencies {
    "implementation"(project(":core:domain"))
    "implementation"(project(":core:designsystem"))
}
