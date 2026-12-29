package io.github.tbltgr.lowcalc

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnreadableDatabaseTest {
    @Test
    fun theAppSaysItCannotReadAndOffersNothingToWrite() {
        // A database that cannot be opened: a directory stands where its file should be.
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertTrue(application.getDatabasePath("lowcalc.db").mkdirs())

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        await("saying so") { activity.node("Lecture impossible") != null }

        assertNull(activity.node("Réglages"))
        assertTrue(application.getDatabasePath("lowcalc.db").isDirectory)
        controller.closeAndDrain()
    }
}
