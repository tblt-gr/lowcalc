package io.github.tbltgr.lowcalc

import android.content.pm.ApplicationInfo
import android.content.pm.FeatureInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the manifest promises, read from the package as the system sees it once installed. */
@RunWith(RobolectricTestRunner::class)
class InstalledPackageTest {
    private val application = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun installed(flags: Int = 0): PackageInfo =
        application.packageManager.getPackageInfo(application.packageName, flags)

    @Test
    fun theDataCannotBeBackedUp() {
        val flags = checkNotNull(installed().applicationInfo).flags

        assertEquals(0, flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun noOtherPermissionIsRequested() {
        // Those of ADR 0003. INTERNET is for the product lookup, CAMERA to read a barcode. The camera
        // view of CameraX brings ACCESS_NETWORK_STATE. AndroidX declares and requests the last one, to
        // keep receivers registered in code private.
        val expected =
            listOf(
                "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.CAMERA",
                "android.permission.INTERNET",
                "${application.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            )

        val requested = installed(PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()

        assertEquals(expected.sorted(), requested.sorted())
    }

    // The camera permission alone would require both features, and leave a device without them out.
    @Test
    fun theCameraIsNotRequired() {
        val features = installed(PackageManager.GET_CONFIGURATIONS).reqFeatures.orEmpty()

        val required =
            features.filter { it.name != null }.associate {
                it.name to (it.flags and FeatureInfo.FLAG_REQUIRED != 0)
            }

        assertEquals(
            mapOf("android.hardware.camera" to false, "android.hardware.camera.autofocus" to false),
            required,
        )
    }

    // A service or a provider that a library adds is seen here: none may report to anyone.
    @Test
    fun theLibrariesAddNoOtherComponent() {
        val info =
            installed(
                PackageManager.GET_SERVICES or
                    PackageManager.GET_PROVIDERS or
                    PackageManager.GET_META_DATA or
                    PackageManager.MATCH_DISABLED_COMPONENTS,
            )

        val services = info.services.orEmpty().associate { it.name to it.enabled }
        val providers = info.providers.orEmpty().map { it.name }
        val initializers =
            info.providers
                .orEmpty()
                .flatMap { it.metaData?.keySet().orEmpty() }
                .sorted()

        assertEquals(
            mapOf(
                // Holds the configuration of CameraX, and is never started.
                "androidx.camera.core.impl.MetadataHolderService" to false,
                "androidx.room3.MultiInstanceInvalidationService" to true,
            ),
            services,
        )
        assertEquals(listOf("androidx.startup.InitializationProvider"), providers)
        assertEquals(
            listOf(
                "androidx.emoji2.text.EmojiCompatInitializer",
                "androidx.lifecycle.ProcessLifecycleInitializer",
                "androidx.profileinstaller.ProfileInstallerInitializer",
                "okhttp3.internal.platform.PlatformInitializer",
            ),
            initializers,
        )
    }

    @Test
    fun onlyTheMainActivityIsExported() {
        val exported = installed(PackageManager.GET_ACTIVITIES).activities.orEmpty().filter { it.exported }

        assertEquals(listOf(MainActivity::class.java.name), exported.map { it.name })
    }

    @Test
    fun theDebugBuildIsNamedApartFromTheRelease() {
        val label = application.packageManager.getApplicationLabel(checkNotNull(installed().applicationInfo))

        assertEquals("LowCalc test", label.toString())
    }
}
