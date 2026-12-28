pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "LowCalc"

include(
    ":app",
    ":core:domain",
    ":core:data",
    ":core:designsystem",
    ":feature:day",
    ":feature:meals",
    ":feature:foods",
    ":feature:settings",
)
