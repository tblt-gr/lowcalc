package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButton
import io.github.tbltgr.lowcalc.core.designsystem.component.FormButtonKind

/** A button of an ingredient: TalkBack adds the [name] of its food, and reads [said] as it changes. */
@Composable
internal fun LineButton(
    label: String,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: FormButtonKind = FormButtonKind.OTHER,
    enabled: Boolean = true,
    said: String? = null,
) {
    val spoken = stringResource(R.string.composer_button_of, label, name)
    FormButton(
        label = label,
        onClick = onClick,
        modifier =
            modifier.semantics {
                contentDescription = spoken
                said?.let { stateDescription = it }
            },
        kind = kind,
        enabled = enabled,
    )
}
