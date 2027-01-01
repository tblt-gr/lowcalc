package io.github.tbltgr.lowcalc.feature.settings

import android.database.SQLException
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class ArchivesRouteTest {
    @get:Rule
    val compose = createComposeRule()

    private var left = 0

    private fun show(
        foods: FakeArchivedFoods = FakeArchivedFoods("Yaourt"),
        meals: FakeArchivedMeals = FakeArchivedMeals("Porridge"),
    ) {
        val operations =
            DataOperations(
                FakeBackupRepository(),
                FakeDocuments(),
                CoroutineScope(Dispatchers.Unconfined),
                Dispatchers.Unconfined,
            )
        val viewModel = ArchivesViewModel(foods, meals, operations)
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ArchivesRoute(onBack = { left++ }, viewModel = viewModel)
            }
        }
    }

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun heading(text: String) = compose.onNode(hasText(text) and isHeading)

    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .positionInRoot.y

    private fun restore(name: String) {
        compose.onNodeWithContentDescription("Restaurer $name").performClick()
        compose.waitForIdle()
    }

    @Test
    fun theTitleAndBackAreThere() {
        show()

        heading("Archives").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").performClick()

        assertEquals(1, left)
    }

    @Test
    fun anArchivedFoodAndMealAreListedEachInItsSection() {
        show()

        heading("Aliments").assertIsDisplayed()
        heading("Repas").assertIsDisplayed()
        val order = listOf("Aliments", "Yaourt", "Repas", "Porridge").map(::top)
        assertEquals(order.sorted(), order)
    }

    @Test
    fun aRowSaysWhatItsButtonRestores() {
        show()

        compose.onNodeWithContentDescription("Restaurer Yaourt").assertHasClickAction()
        // What is read is that alone, not "Restaurer" twice.
        compose.onNode(hasText("Restaurer")).assertDoesNotExist()
    }

    @Test
    fun anItemRestoredLeavesTheListWithItsSection() {
        show()

        restore("Yaourt")

        compose.onNodeWithText("Yaourt").assertDoesNotExist()
        compose.onNodeWithText("Aliments").assertDoesNotExist()
        compose.onNodeWithText("Porridge").assertIsDisplayed()

        restore("Porridge")

        compose.onNodeWithText("Aucune archive").assertIsDisplayed()
        compose.onNodeWithText("Ce que tu archives apparaît ici.").assertIsDisplayed()
        compose.onNodeWithText("Repas").assertDoesNotExist()
    }

    @Test
    fun nothingArchivedIsSaid() {
        show(FakeArchivedFoods(), FakeArchivedMeals())

        compose.onNodeWithText("Aucune archive").assertIsDisplayed()
    }

    @Test
    fun aRestoreThatFailsIsSaidAndKeepsTheRow() {
        show(FakeArchivedFoods("Yaourt").apply { writeFailure = SQLException("disk is full") })

        restore("Yaourt")

        compose.onNodeWithText("La restauration a échoué.").assertIsDisplayed()
        compose.onNodeWithText("Yaourt").assertIsDisplayed()
    }

    @Test
    fun archivesThatCannotBeReadAreSaid() {
        show(
            FakeArchivedFoods("Yaourt").apply { readFailure = SQLException("damaged") },
            FakeArchivedMeals("Porridge").apply { readFailure = SQLException("damaged") },
        )

        compose.onNodeWithText("Les archives n’ont pas pu être lues.").assertIsDisplayed()
        compose.onNodeWithText("Aucune archive").assertDoesNotExist()
    }

    @Test
    fun aLongListScrollsToItsLastRow() {
        show(
            FakeArchivedFoods(*Array(30) { "Aliment $it" }),
            FakeArchivedMeals(*Array(30) { "Repas type $it" }),
        )

        compose
            .onNode(hasScrollToIndexAction())
            .performScrollToNode(hasContentDescription("Restaurer Repas type 29"))

        compose.onNodeWithContentDescription("Restaurer Repas type 29").assertIsDisplayed()
    }
}
