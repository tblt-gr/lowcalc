package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.unit.dp

internal val noError = SemanticsMatcher.keyNotDefined(SemanticsProperties.Error)

/** In the window of a sheet, apart from the screen under it. */
internal val inSheet = hasAnyAncestor(isDialog())

internal fun SemanticsNodeInteraction.assertHasError(message: String) =
    assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, message))

internal fun SemanticsNodeInteraction.assertHeightIsAtLeast(height: Int) = assertHeightIsAtLeast(height.dp)

internal fun SemanticsNodeInteraction.editableText(): String =
    fetchSemanticsNode().config[SemanticsProperties.EditableText].text
