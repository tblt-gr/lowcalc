package io.github.tbltgr.lowcalc

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import java.time.Duration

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

    @Test
    fun comingBackReadsTheDatabaseAgain() {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        val file = application.getDatabasePath("lowcalc.db")
        checkNotNull(file.parentFile).mkdirs()
        file.writeText("not a database ".repeat(500))
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        await("saying so") { activity.node("Lecture impossible") != null }

        // The failure has passed by the time the app comes back.
        assertTrue(file.delete())
        controller.pause().stop()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6))
        controller.restart().start().resume()

        await("showing the tabs") { activity.node("Réglages") != null }
        controller.closeAndDrain()
    }
}
