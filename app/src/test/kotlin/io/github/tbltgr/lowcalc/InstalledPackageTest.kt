package io.github.tbltgr.lowcalc

import android.content.pm.ApplicationInfo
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
        // INTERNET is for the product lookup. AndroidX declares and requests the other one, to keep
        // receivers registered in code private.
        val expected =
            listOf(
                "android.permission.INTERNET",
                "${application.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            )

        val requested = installed(PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()

        assertEquals(expected, requested.toList())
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
