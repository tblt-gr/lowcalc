plugins {
    id("org.jetbrains.kotlin.jvm")
    id("com.android.lint")
}

configureKotlin()

lint {
    strict()
}
