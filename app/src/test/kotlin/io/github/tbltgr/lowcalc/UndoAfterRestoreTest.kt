package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.feature.foods.FoodsViewModel
import io.github.tbltgr.lowcalc.feature.meals.MealsViewModel
import io.github.tbltgr.lowcalc.feature.settings.SettingsViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

private const val MESSAGE = "«\u00A0Pomme\u00A0» archivé"

private val Apple =
    Food(1, "Pomme", FoodBase.G100, null, Nutrients(emptyMap()), FoodOrigin.MANUAL, Instant.EPOCH, Instant.EPOCH, null)

private val Porridge = SavedMeal(1, "Porridge", emptyList(), null)

/** A restore gives the ids of the former data to other things: a message that holds one is dropped. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class UndoAfterRestoreTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(BareActivityRule()).around(compose)

    private val backups = FakeBackupRepository()

    @Before
    fun setUp() {
        val pages =
            fakedPages(
                settings = SettingsViewModel(FakeProfileRepository()),
                foods = FoodsViewModel(FakeFoodRepository(Apple), SavedStateHandle()),
                meals = MealsViewModel(FakeSavedMealRepository(Porridge), SavedStateHandle()),
                data = fakeData(backups),
            )
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                AppShell(initialTab = Tab.FOODS, page = pages)
            }
        }
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun archive() {
        compose.onNodeWithContentDescription("Pomme, ", substring = true).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        click("Archiver")
        compose.onNodeWithText(MESSAGE).assertIsDisplayed()
    }

    /** Picks a file to restore, up to the confirmation. */
    private fun pick() {
        tab("Réglages")
        compose.pickABackup()
    }

    private fun tab(label: String) {
        compose.tab(label).performClick()
        compose.waitForIdle()
    }

    @Test
    fun aMessagePendingBeforeARestoreIsGoneAfterIt() {
        archive()
        pick()

        click("Restaurer")
        compose.onNodeWithText("Données restaurées.").assertIsDisplayed()
        tab("Aliments")

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
    }

    @Test
    fun theMessageOfAMealIsDroppedToo() {
        val message = "«\u00A0Porridge\u00A0» archivé"
        tab("Repas")
        compose.onNodeWithContentDescription("Porridge,", substring = true).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        click("Archiver")
        compose.onNodeWithText(message).assertIsDisplayed()
        pick()

        click("Restaurer")
        tab("Repas")

        compose.onNodeWithText(message).assertDoesNotExist()
    }

    @Test
    fun withoutARestoreTheMessageIsStillThere() {
        archive()
        pick()

        click("Annuler")
        tab("Aliments")

        compose.onNodeWithText(MESSAGE).assertIsDisplayed()
    }

    // Tapped then, "Annuler" would act on an id of data that is on its way out.
    @Test
    fun aPendingMessageIsGoneAsSoonAsTheRestoreIsConfirmed() {
        backups.restoreGate = CompletableDeferred()
        archive()
        pick()

        click("Restaurer")
        tab("Aliments")

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
    }

    @Test
    fun aMessageMadeWhileARestoreRunsIsGoneAfterIt() {
        val gate = CompletableDeferred<Unit>()
        backups.restoreGate = gate
        pick()
        click("Restaurer")
        tab("Aliments")
        archive()

        compose.runOnUiThread { gate.complete(Unit) }
        compose.waitForIdle()

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
    }
}
