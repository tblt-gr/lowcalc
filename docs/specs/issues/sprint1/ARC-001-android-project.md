---
id: ARC-001
title: Multi-module Android project
sprint: 1
release: v0.1.0
order: 2
area: architecture
depends_on: [DOC-001]
---

## Problem and scope

There is no Android project yet. This ticket creates the Gradle build, the modules of `docs/architecture.md`, shared convention plugins and an empty activity.

Files: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, the Gradle wrapper, `build-logic/`, `config/debug.keystore`, one `build.gradle.kts` per module, the manifest, `LowCalcApplication` and `MainActivity`, plus commands and traps in `AGENTS.md`, SDK setup and layout in `CONTRIBUTING.md`.

Versions, all declared in the catalog: Gradle 9.9.4, Android Gradle Plugin 9.5.3, Kotlin 2.5.0, KSP 2.3.16, Compose BOM 2026.12.00, activity 1.13.1, lifecycle 2.11.1, Hilt 2.61, `androidx.hilt` 1.4.0, Room 3 3.0.3, `androidx.sqlite` 2.7.1, coroutines 1.11.0, Spotless 8.12.0, ktlint 1.8.0, Compose ktlint rules 0.6.10, Robolectric 4.18.1, Roborazzi 1.84.0, Turbine 1.2.1, JUnit 4.13.2.

## Dependencies

DOC-001.

## Acceptance criteria

- [ ] The SDK is installed with `platform-tools`, `platforms/android-37.1` and `build-tools/36.0.0` (`sdkmanager --list_installed`). Installing them means accepting the [SDK terms](https://developer.android.com/studio/terms), so the person installing reads them first. `CONTRIBUTING.md` gives the steps.
- [ ] Modules `:app`, `:core:domain`, `:core:data`, `:core:designsystem`, `:feature:day`, `:feature:meals`, `:feature:foods`, `:feature:settings` exist.
- [ ] Convention plugins `lowcalc.android.application`, `lowcalc.android.library`, `lowcalc.android.compose`, `lowcalc.android.feature` and `lowcalc.jvm.library` exist; `lowcalc.android.feature` adds `:core:domain` and `:core:designsystem`.
- [ ] The conventions set the SDK levels and JDK 21, `allWarningsAsErrors`, and Lint with `warningsAsErrors` and `abortOnError`.
- [ ] `org.jetbrains.kotlin.android` is not applied; `build-logic` has the Kotlin Gradle plugin on its classpath.
- [ ] `gradle.properties` enables the build and configuration caches and sets `org.gradle.jvmargs` with `-Xmx2g`.
- [ ] `config/debug.keystore` (alias `androiddebugkey`, passwords `android`, `CN=Android Debug`, valid 10,000 days) signs the debug build type.
- [ ] `LowCalcApplication` has `@HiltAndroidApp`; `MainActivity` extends `ComponentActivity` with `@AndroidEntryPoint`.
- [ ] The manifest sets `android:allowBackup="false"` and data extraction rules that exclude everything, device transfer included, and declares no permission.
- [ ] `./gradlew check :app:assembleDebug` succeeds and produces `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] `aapt2 dump badging` on that APK shows package `io.github.tbltgr.lowcalc.debug`, SDK 28, target 37, and no permission other than the `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` added by AndroidX.
- [ ] `AGENTS.md` and `CONTRIBUTING.md` no longer describe the delivered project, commands and layout as future.

## Business invariants

- The debug key is shared on purpose so that local and CI builds update each other. No other key is ever committed.
- The app requests no permission and backs nothing up.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
