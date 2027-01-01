package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val Weights =
    listOf(
        Nutrient.PROTEIN,
        Nutrient.CARBS,
        Nutrient.FAT,
        Nutrient.FIBER,
        Nutrient.SALT,
        Nutrient.SUGAR,
    )

class FoodFormErrorsTest : FoodFormViewModelSupport() {
    private val repository = FakeFormRepository()
    private val viewModel by lazy { newForm(repository) }

    private val errors get() = viewModel.form.shownErrors

    private fun assertRefused(vararg expected: Pair<FormTarget, FormError>) {
        viewModel.save()

        assertEquals(mapOf(*expected), errors)
        assertEquals(emptyList<String>(), repository.writes)
        assertNull(viewModel.form.done)
    }

    @Test
    fun noErrorShowsBeforeASaveIsAsked() {
        viewModel.number(Nutrient.ENERGY, "abc")

        assertEquals(emptyMap<FormTarget, FormError>(), errors)
    }

    @Test
    fun anEmptyFormAsksForTheNameTheEnergyAndTheMacros() {
        assertRefused(
            FormTarget.NAME to FormError.Required,
            FormTarget.ENERGY to FormError.Required,
            FormTarget.PROTEIN to FormError.Required,
            FormTarget.CARBS to FormError.Required,
            FormTarget.FAT to FormError.Required,
        )
    }

    @Test
    fun aBlankNameIsMissing() {
        viewModel.typeRequired(name = " \u00A0 ")

        assertRefused(FormTarget.NAME to FormError.Required)
    }

    @Test
    fun aNameOfMoreThanTwoHundredCharactersIsRefused() {
        viewModel.typeRequired(name = "a".repeat(201))

        assertRefused(FormTarget.NAME to FormError.NameTooLong)
    }

    // As it is stored: without the spaces around it.
    @Test
    fun aNameOfTwoHundredCharactersIsAccepted() {
        viewModel.typeRequired(name = "  ${"a".repeat(200)}  ")

        viewModel.save()

        assertEquals(FormDone.Saved(1), viewModel.form.done)
    }

    @Test
    fun aTextThatIsNoPositiveNumberIsRefusedInEveryField() {
        viewModel.typeRequired(energy = "-1", protein = "1,2,3", carbs = "1 000", fat = "1e3")
        viewModel.number(Nutrient.FIBER, ".")
        viewModel.number(Nutrient.SALT, "NaN")
        viewModel.number(Nutrient.SUGAR, "deux")
        viewModel.freeSugar(FreeSugarKind.VALUE)
        viewModel.number(Nutrient.FREE_SUGAR, "+1")

        val targets = Nutrient.entries.map { it.target }

        assertRefused(*targets.map { it to FormError.NotANumber }.toTypedArray())
    }

    @Test
    fun aWeightAboveAHundredGramsOrNineHundredKilocaloriesIsRefused() {
        // Once: chosen again, it would be cleared.
        viewModel.freeSugar(FreeSugarKind.VALUE)
        listOf(FoodBase.G100, FoodBase.ML100).forEach { base ->
            viewModel.base(base)
            viewModel.typeRequired(energy = "900,1")
            Weights.forEach { viewModel.number(it, "100,1") }
            viewModel.number(Nutrient.FREE_SUGAR, "100,1")

            val expected =
                Weights.map { it.target to FormError.AboveLimit(it, 100.0, base) } +
                    (FormTarget.ENERGY to FormError.AboveLimit(Nutrient.ENERGY, 900.0, base)) +
                    (
                        FormTarget.FREE_SUGAR_VALUE to
                            FormError.AboveLimit(Nutrient.FREE_SUGAR, 100.0, base)
                    )
            assertRefused(*expected.toTypedArray())
        }
    }

    @Test
    fun theLimitsThemselvesAreAccepted() {
        viewModel.typeRequired(energy = "900", protein = "100", carbs = "100", fat = "100")
        Weights.forEach { viewModel.number(it, "100") }

        viewModel.save()

        assertEquals(FormDone.Saved(1), viewModel.form.done)
    }

    @Test
    fun aPieceTakesUpToAHundredThousand() {
        viewModel.base(FoodBase.PIECE)
        viewModel.typeRequired(energy = "100001", protein = "100001")

        assertRefused(
            FormTarget.ENERGY to FormError.AboveLimit(Nutrient.ENERGY, 100_000.0, FoodBase.PIECE),
            FormTarget.PROTEIN to FormError.AboveLimit(Nutrient.PROTEIN, 100_000.0, FoodBase.PIECE),
        )
    }

    @Test
    fun aFreeSugarAboveTheTotalSugarIsRefused() {
        viewModel.typeRequired()
        viewModel.number(Nutrient.SUGAR, "4")
        viewModel.freeSugar(FreeSugarKind.VALUE)
        viewModel.number(Nutrient.FREE_SUGAR, "4,1")

        assertRefused(FormTarget.FREE_SUGAR_VALUE to FormError.FreeSugarAboveSugar)
    }

    // The total sugar says it: the free sugar only follows.
    @Test
    fun aTotalSugarAboveItsLimitIsSaidOnceWithAll() {
        viewModel.typeRequired()
        viewModel.number(Nutrient.SUGAR, "101")
        viewModel.freeSugar(FreeSugarKind.ALL)

        assertRefused(FormTarget.SUGAR to FormError.AboveLimit(Nutrient.SUGAR, 100.0, FoodBase.G100))
    }

    @Test
    fun allNeedsTheTotalSugar() {
        viewModel.typeRequired()
        viewModel.freeSugar(FreeSugarKind.ALL)

        assertRefused(FormTarget.FREE_SUGAR to FormError.AllNeedsSugar)
    }

    @Test
    fun aValueNotChosenIsNotJudged() {
        viewModel.typeRequired()
        viewModel.number(Nutrient.FREE_SUGAR, "abc")
        viewModel.freeSugar(FreeSugarKind.NONE)

        viewModel.save()

        assertEquals(FormDone.Saved(1), viewModel.form.done)
    }

    @Test
    fun anErrorGoesAsSoonAsItIsMendedAndTheFirstOneIsAskedForTheFocus() {
        viewModel.typeRequired(protein = "", fat = "x")

        viewModel.save()
        assertEquals(FormTarget.PROTEIN, viewModel.form.attention)
        viewModel.attended()
        viewModel.number(Nutrient.PROTEIN, "3")

        assertNull(viewModel.form.attention)
        assertEquals(mapOf(FormTarget.FAT to FormError.NotANumber), errors)
    }

    @Test
    fun anEnergyFarFromTheMacrosIsSaidAndStillSaved() {
        viewModel.typeRequired(energy = "100")

        assertEquals(355.0, viewModel.form.macroEnergy())
        viewModel.save()

        assertEquals(FormDone.Saved(1), viewModel.form.done)
    }

    @Test
    fun nothingIsJudgedWhileAMacroOrTheEnergyIsUnknownOrNoNumber() {
        viewModel.typeRequired(energy = "100", fat = "")
        assertNull(viewModel.form.macroEnergy())

        viewModel.number(Nutrient.FAT, "x")
        assertNull(viewModel.form.macroEnergy())

        viewModel.number(Nutrient.FAT, "7")
        viewModel.number(Nutrient.ENERGY, "355")
        assertNull(viewModel.form.macroEnergy())
    }
}
