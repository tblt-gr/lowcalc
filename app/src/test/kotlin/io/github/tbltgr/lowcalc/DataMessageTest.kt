package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val RESTORED = "Données restaurées."

/** In the pager of the app, where a tab left is a screen left. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class DataMessageTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(BareActivityRule()).around(compose)

    private val backups = FakeBackupRepository()

    @Before
    fun setUp() {
        val pages = fakedPages(settings = SettingsViewModel(FakeProfileRepository()), data = fakeData(backups))
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                AppShell(initialTab = Tab.SETTINGS, page = pages)
            }
        }
    }

    private fun tab(label: String) {
        compose.tab(label).performClick()
        compose.waitForIdle()
    }

    private fun restore() {
        compose.pickABackup()
        compose.onNodeWithText("Restaurer").performClick()
        compose.waitForIdle()
    }

    @Test
    fun aMessageSeenIsNotSaidAgainOnReturningToTheTab() {
        restore()
        compose.onNodeWithText(RESTORED).assertIsDisplayed()

        tab("Aliments")
        tab("Réglages")

        compose.onNodeWithText(RESTORED).assertDoesNotExist()
    }

    @Test
    fun aRestoreThatEndsOnAnotherTabIsSaidOnceOnReturn() {
        val gate = CompletableDeferred<Unit>()
        backups.restoreGate = gate
        restore()
        tab("Journée")

        compose.runOnUiThread { gate.complete(Unit) }
        compose.waitForIdle()
        tab("Réglages")

        compose.onNodeWithText(RESTORED).assertIsDisplayed()
        tab("Journée")
        tab("Réglages")
        compose.onNodeWithText(RESTORED).assertDoesNotExist()
    }
}
