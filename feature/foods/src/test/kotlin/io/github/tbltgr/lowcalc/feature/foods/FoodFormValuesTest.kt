package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

private val Required =
    arrayOf(Nutrient.ENERGY to 362.0, Nutrient.PROTEIN to 13.0, Nutrient.CARBS to 60.0, Nutrient.FAT to 7.0)

/** Values that a text, a rounding or a sum of binary numbers would change. */
private val Awkward: List<Food> =
    listOf(
        stored(values = Required),
        stored(
            values =
                arrayOf(
                    Nutrient.ENERGY to 900.0,
                    Nutrient.PROTEIN to 0.1 + 0.2,
                    Nutrient.CARBS to 1e-7,
                    Nutrient.FAT to 1.0 / 3,
                    Nutrient.FIBER to 0.0,
                    Nutrient.SALT to 4.9e-324,
                    Nutrient.SUGAR to 12.345678901234567,
                ),
        ),
        stored(
            base = FoodBase.PIECE,
            values =
                arrayOf(
                    Nutrient.ENERGY to 100_000.0,
                    Nutrient.PROTEIN to 99_999.99999999999,
                    Nutrient.CARBS to 100_000.0,
                    Nutrient.FAT to 0.0,
                    Nutrient.SUGAR to 5.0,
                    Nutrient.FREE_SUGAR to 0.0,
                ),
        ),
        // Read as "Tout", a hair apart from the total sugar, above it then below.
        stored(values = arrayOf(*Required, Nutrient.SUGAR to 0.3, Nutrient.FREE_SUGAR to 0.1 + 0.2)),
        stored(values = arrayOf(*Required, Nutrient.SUGAR to 0.1 + 0.2, Nutrient.FREE_SUGAR to 0.3)),
        stored(values = arrayOf(*Required, Nutrient.SUGAR to 0.0, Nutrient.FREE_SUGAR to 1e-10)),
        stored(values = arrayOf(*Required, Nutrient.SUGAR to 10.0, Nutrient.FREE_SUGAR to 0.1 + 0.2)),
        stored(values = arrayOf(*Required, Nutrient.FREE_SUGAR to 2.5)),
        stored(
            name = "Compote  de pommes",
            base = FoodBase.ML100,
            barcode = "3000000000017",
            origin = FoodOrigin.OFF,
            values = Required,
        ),
        stored(origin = FoodOrigin.IMPORT, archivedAt = Instant.ofEpochMilli(5), values = Required),
    )

class FoodFormValuesTest : FoodFormViewModelSupport() {
    @Test
    fun aNewFoodWithTheRequiredFieldsStoresTheOthersAsUnknown() {
        val repository = FakeFormRepository()
        val viewModel = newForm(repository)

        viewModel.typeRequired(protein = "13,5", carbs = "60.25")
        viewModel.save()

        val food = repository.rows.values.single()
        assertEquals(
            mapOf(
                Nutrient.ENERGY to 362.0,
                Nutrient.PROTEIN to 13.5,
                Nutrient.CARBS to 60.25,
                Nutrient.FAT to 7.0,
            ),
            food.nutrients.values,
        )
        assertEquals("Riz", food.name)
        assertEquals(FoodBase.G100, food.base)
        assertEquals(FoodOrigin.MANUAL, food.origin)
        assertNull(food.barcode)
        assertEquals(FormDone.Saved(1), viewModel.form.done)
    }

    @Test
    fun aTypedZeroIsStoredAsZero() {
        val repository = FakeFormRepository()
        val viewModel = newForm(repository)

        viewModel.typeRequired(energy = "0", protein = "0", carbs = "0", fat = "0")
        listOf(Nutrient.FIBER, Nutrient.SALT, Nutrient.SUGAR).forEach { viewModel.number(it, "0") }
        viewModel.save()

        val values =
            repository.rows.values
                .single()
                .nutrients.values
        assertEquals(Nutrient.entries.filter { it != Nutrient.FREE_SUGAR }.associateWith { 0.0 }, values)
    }

    @Test
    fun anOpenedFoodShowsItsValuesNeverRounded() {
        val viewModel = formOn(FakeFormRepository(Awkward[1]))

        assertEquals("0,30000000000000004", viewModel.form.input.number(Nutrient.PROTEIN))
        assertEquals("0,0000001", viewModel.form.input.number(Nutrient.CARBS))
        assertEquals("0", viewModel.form.input.number(Nutrient.FIBER))
        assertEquals("", viewModel.form.input.number(Nutrient.FREE_SUGAR))
    }

    @Test
    fun savingAnUntouchedFoodStoresTheSameValues() {
        Awkward.forEach { food ->
            val repository = FakeFormRepository(food)
            val viewModel = formOn(repository)

            viewModel.save()

            val after = repository.rows.getValue(1)
            assertEquals(food, after.copy(updatedAt = food.updatedAt))
            assertEquals(food.bits(), after.bits())
            assertEquals(FormDone.Saved(1), viewModel.form.done)
        }
    }

    @Test
    fun savingAfterTheDeathOfTheProcessStoresTheSameValuesToo() {
        Awkward.forEach { food ->
            val repository = FakeFormRepository(food)
            val handle = androidx.lifecycle.SavedStateHandle(mapOf("id" to 1L))
            formOn(repository, handle = handle)

            formOn(repository, handle = handle.copied()).save()

            assertEquals(food.bits(), repository.rows.getValue(1).bits())
        }
    }

    @Test
    fun aStoredFreeSugarReadsBackAsItsChoice() {
        fun choiceOf(vararg values: Pair<Nutrient, Double>) =
            formOn(FakeFormRepository(stored(values = arrayOf(*Required, *values))))
                .form.input.freeSugar

        assertNull(choiceOf())
        assertEquals(FreeSugarKind.NONE, choiceOf(Nutrient.SUGAR to 4.0, Nutrient.FREE_SUGAR to 0.0))
        assertEquals(FreeSugarKind.NONE, choiceOf(Nutrient.SUGAR to 0.0, Nutrient.FREE_SUGAR to 0.0))
        assertEquals(FreeSugarKind.ALL, choiceOf(Nutrient.SUGAR to 4.0, Nutrient.FREE_SUGAR to 4.0))
        assertEquals(FreeSugarKind.VALUE, choiceOf(Nutrient.SUGAR to 4.0, Nutrient.FREE_SUGAR to 1.0))
        assertEquals(FreeSugarKind.VALUE, choiceOf(Nutrient.FREE_SUGAR to 1.0))
    }

    @Test
    fun allFollowsTheTotalSugarAsItIsTyped() {
        val repository = FakeFormRepository(Awkward[3])
        val viewModel = formOn(repository)

        viewModel.number(Nutrient.SUGAR, "0,")
        viewModel.number(Nutrient.SUGAR, "0,8")
        viewModel.save()

        val values = repository.rows.getValue(1).nutrients
        assertEquals(0.8, values[Nutrient.FREE_SUGAR])
        assertEquals(0.8, values[Nutrient.SUGAR])
    }

    @Test
    fun eachChoiceOfFreeSugarStoresItsValue() {
        fun storedWith(
            kind: FreeSugarKind,
            value: String = "",
        ): Double? {
            val repository = FakeFormRepository()
            val viewModel = newForm(repository)
            viewModel.typeRequired()
            viewModel.number(Nutrient.SUGAR, "12")
            viewModel.freeSugar(kind)
            viewModel.number(Nutrient.FREE_SUGAR, value)
            viewModel.save()
            return repository.rows.values
                .single()
                .nutrients[Nutrient.FREE_SUGAR]
        }

        assertEquals(0.0, storedWith(FreeSugarKind.NONE))
        assertEquals(12.0, storedWith(FreeSugarKind.ALL))
        assertEquals(5.5, storedWith(FreeSugarKind.VALUE, "5,5"))
        assertNull(storedWith(FreeSugarKind.VALUE))
    }

    @Test
    fun choosingTheChosenFreeSugarAgainMakesItUnknown() {
        val repository =
            FakeFormRepository(stored(values = arrayOf(*Required, Nutrient.SUGAR to 4.0, Nutrient.FREE_SUGAR to 4.0)))
        val viewModel = formOn(repository)

        viewModel.freeSugar(FreeSugarKind.ALL)
        viewModel.save()

        assertNull(viewModel.form.input.freeSugar)
        assertNull(repository.rows.getValue(1).nutrients[Nutrient.FREE_SUGAR])
        assertEquals(4.0, repository.rows.getValue(1).nutrients[Nutrient.SUGAR])
    }
}

private fun Food.bits() = nutrients.values.mapValues { it.value.toRawBits() }
