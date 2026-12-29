package io.github.tbltgr.lowcalc

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnreadableDatabaseTest {
    @get:Rule
    val giveUp = GiveUpRule()

    @Test
    fun theAppSaysItCannotReadADamagedDatabaseAndKeepsIt() {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        val file = application.getDatabasePath("lowcalc.db")
        val damaged = "not a database ".repeat(500).toByteArray()
        checkNotNull(file.parentFile).mkdirs()
        file.writeBytes(damaged)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        await("saying so") { activity.node("Lecture impossible") != null }

        assertNull(activity.node("Réglages"))
        // SQLite's own verdict: the failure is the damage, not something the test set up wrong.
        val cause = ShadowLog.getLogsForTag("MainViewModel").single().throwable
        assertTrue(cause.toString(), "file is not a database" in cause.message.orEmpty())
        assertArrayEquals(damaged, file.readBytes())
        controller.closeAndDrain()
    }
}
