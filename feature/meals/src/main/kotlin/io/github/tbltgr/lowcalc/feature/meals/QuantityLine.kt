package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import io.github.tbltgr.lowcalc.core.designsystem.component.FigureField
import io.github.tbltgr.lowcalc.core.designsystem.component.FormFocus
import io.github.tbltgr.lowcalc.core.designsystem.component.figureFieldWidth
import io.github.tbltgr.lowcalc.core.designsystem.component.formPlace
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

// The widest quantity the line shows whole beside its steps: four digits and a decimal.
private const val WIDEST_FIGURE = "8888,8"

/** The quantity of an ingredient between its steps, and under them all what is wrong with it. */
@Composable
internal fun QuantityLine(
    ingredient: LineContent,
    error: String?,
    focus: FormFocus<ComposerTarget>,
    next: Long?,
    actions: LineActions,
    modifier: Modifier = Modifier,
) {
    val key = ingredient.line.key
    val unit = ingredient.unit()
    val room = figureFieldWidth(WIDEST_FIGURE, unit)
    // Apart, so that its error is not read with the name of the food.
    Box(modifier.semantics(mergeDescendants = true) {}) {
        FigureField(
            value = ingredient.line.quantity,
            onValueChange = { actions.onQuantity(key, it) },
            label = stringResource(R.string.composer_quantity),
            spokenLabel = stringResource(R.string.composer_quantity_of, ingredient.food.name),
            unit = unit,
            placeholder = stringResource(R.string.composer_quantity_empty),
            inputModifier = Modifier.formPlace(focus, ComposerTarget.Quantity(key)),
            error = error,
            imeAction = if (next == null) ImeAction.Done else ImeAction.Next,
            onNext = next?.let { { focus.request(ComposerTarget.Quantity(it)) } },
            showLabel = false,
            frame = { input -> Steps(ingredient, actions, room, input) },
        )
    }
}

/** The steps down, the largest first, the [field], then the steps up. */
@Composable
private fun Steps(
    ingredient: LineContent,
    actions: LineActions,
    fieldRoom: Dp,
    field: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val key = ingredient.line.key
    val name = ingredient.food.name
    val base = ingredient.food.base
    // Read by TalkBack as it changes under the finger, on the button that changed it.
    val quantity =
        stringResource(R.string.composer_quantity_said, ingredient.line.quantity, ingredient.unit().symbol)
    // Measured here: a Material button asks for more than a sign and a figure need.
    val measurer = rememberTextMeasurer()
    val style = LowCalcTheme.typography.body
    val labels = ingredient.steps.flatMap { base.stepTexts(it.amount).run { listOf(less, more) } }
    val widest = labels.maxOf { measurer.measure(it, style).size.width }
    val padding = LowCalcTheme.spacing.xxs * 2
    val buttonRoom = with(LocalDensity.current) { widest.toDp() } + padding
    FieldBetweenSteps(ingredient.steps.size, fieldRoom, buttonRoom, modifier) {
        ingredient.steps.asReversed().forEach { step ->
            val texts = base.stepTexts(step.amount)
            LineButton(
                label = texts.less,
                name = name,
                onClick = { actions.onDecrease(key, step.amount) },
                enabled = step.canDecrease,
                said = quantity,
                action = texts.lessSaid,
                tight = true,
            )
        }
        field()
        ingredient.steps.forEach { step ->
            val texts = base.stepTexts(step.amount)
            LineButton(
                label = texts.more,
                name = name,
                onClick = { actions.onIncrease(key, step.amount) },
                enabled = step.canIncrease,
                said = quantity,
                action = texts.moreSaid,
                tight = true,
            )
        }
    }
}

/**
 * One line: the buttons, each [buttonRoom] wide and a touch target at least, around the field, which is the
 * child after [before] of them. When the field would get less than [fieldRoom], it takes a line, and the buttons
 * share the one under it.
 */
@Composable
private fun FieldBetweenSteps(
    before: Int,
    fieldRoom: Dp,
    buttonRoom: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val spacing = LowCalcTheme.spacing.xxs
    val target = LowCalcTheme.sizes.touchTarget
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = spacing.roundToPx()
        val field = measurables[before]
        val buttons = measurables - field
        val button = maxOf(target, buttonRoom).roundToPx()
        val room = width - (button + gap) * buttons.size
        val oneLine = room >= fieldRoom.roundToPx()
        val input = field.measure(Constraints.fixedWidth(if (oneLine) room else width))
        val tallest = buttons.maxOf { it.minIntrinsicHeight(button) }
        val height = maxOf(tallest, if (oneLine) input.height else target.roundToPx())
        val shared = width - gap * (buttons.size - 1)
        val steps =
            buttons.mapIndexed { index, measurable ->
                // Cumulated bounds, so that the shares add up to the whole width.
                val share = shared * (index + 1) / buttons.size - shared * index / buttons.size
                measurable.measure(Constraints.fixed(if (oneLine) button else share, height))
            }
        val total = if (oneLine) height else input.height + gap + height
        layout(width, total) {
            if (oneLine) {
                var x = 0
                (steps.take(before) + input + steps.drop(before)).forEach {
                    it.placeRelative(x, (height - it.height) / 2)
                    x += it.width + gap
                }
            } else {
                input.placeRelative(0, 0)
                var x = 0
                steps.forEach {
                    it.placeRelative(x, input.height + gap)
                    x += it.width + gap
                }
            }
        }
    }
}
