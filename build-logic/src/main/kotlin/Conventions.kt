import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.Lint
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.number(alias: String): Int = findVersion(alias).get().requiredVersion.toInt()

internal fun Project.configureKotlin() {
    extensions.configure<KotlinBaseExtension> { jvmToolchain(libs.number("jdk")) }
    tasks.withType<KotlinCompilationTask<*>>().configureEach { compilerOptions.allWarningsAsErrors.set(true) }
    patchToolLibraries()
}

// Lint and the annotation processors run on classpaths of their own, apart from the plugin classpath.
private fun Project.patchToolLibraries() {
    configurations.matching { it.name == "androidLintTool" || it.name == "ksp" }.configureEach {
        libs.findBundle("patched-build").get().get().forEach { library ->
            dependencyConstraints.add(
                project.dependencies.constraints.create(library) {
                    because("patches a known vulnerability in a library of the build tools")
                },
            )
        }
    }
}

internal fun Project.configureAndroid() {
    extensions.configure<CommonExtension> {
        compileSdk {
            version =
                release(libs.number("android-compileSdk")) {
                    minorApiLevel = libs.number("android-compileSdkMinor")
                }
        }
        defaultConfig.minSdk = libs.number("android-minSdk")
        lint.strict()
    }
    configureKotlin()
    supportKotlinMetadataInHilt()
}

// Hilt reads Kotlin metadata with a library older than our Kotlin: give its processor the current one.
// Workaround from https://github.com/google/dagger/issues/5001. Remove once Hilt reads Kotlin 2.5 metadata.
private fun Project.supportKotlinMetadataInHilt() {
    pluginManager.withPlugin("com.google.dagger.hilt.android") {
        dependencies.add("ksp", libs.findLibrary("kotlin-metadata-jvm").get())
    }
}

internal fun Lint.strict() {
    warningsAsErrors = true
    abortOnError = true
    // Dependabot owns version updates: a newer release must not fail the build of unchanged code.
    informational += listOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
}
