package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val MESSAGE = "Pomme retirée"

@RunWith(RobolectricTestRunner::class)
class UndoDropTest {
    @get:Rule
    val compose = createComposeRule()

    private var item by mutableStateOf<UndoableItem?>(null)
    private var shown by mutableStateOf(true)
    private val calls = mutableListOf<String>()

    @Before
    fun setUp() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                if (shown) {
                    UndoOffer(
                        item = item,
                        message = item?.let { "${it.name} retirée" },
                        undoLabel = "Annuler",
                        onUndo = {
                            calls += "undo ${it.id}"
                            item = null
                        },
                        onClose = {
                            calls += "close ${it.id}"
                            item = null
                        },
                    )
                }
            }
        }
    }

    private fun run(block: () -> Unit) {
        compose.runOnIdle(block)
        compose.waitForIdle()
    }

    private fun offer() = run { item = UndoableItem(1, "Pomme") }

    @Test
    fun aMessageOnScreenGoesAtOnceAndCloses() {
        offer()
        compose.onNodeWithText(MESSAGE).assertIsDisplayed()

        run { dropPendingUndos() }

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
        assertEquals(listOf("close 1"), calls)
    }

    @Test
    fun aMessageOffScreenDoesNotComeBack() {
        offer()
        run { shown = false }
        run { dropPendingUndos() }

        run { shown = true }

        compose.onNodeWithText(MESSAGE).assertDoesNotExist()
        assertEquals(listOf("close 1"), calls)
    }

    @Test
    fun aMessageMadeAfterwardsIsOffered() {
        run { dropPendingUndos() }

        offer()

        compose.onNodeWithText(MESSAGE).assertIsDisplayed()
    }
}
