package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.nextUp

private val REQUIRED = listOf(Nutrient.ENERGY, Nutrient.PROTEIN, Nutrient.CARBS, Nutrient.FAT)
private val PER_HUNDRED = listOf(FoodBase.G100, FoodBase.ML100)
private const val PER_PIECE_LIMIT = 100_000.0

class FoodProblemsTest {
    private val none = emptySet<FoodProblem>()

    private fun limitOf(nutrient: Nutrient) = if (nutrient == Nutrient.ENERGY) 900.0 else 100.0

    @Test
    fun `a food with its name, energy and macros has no problem`() {
        for (base in FoodBase.entries) {
            assertEquals("$base", none, draft(base = base).problems())
        }
    }

    @Test
    fun `a blank name is refused`() {
        // The last two are a no-break space and a narrow no-break space.
        for (name in listOf("", "   ", "\t\n", "\u00A0", " \u202F ")) {
            assertEquals("'$name'", setOf(FoodProblem.BlankName), draft(name = name).problems())
        }
    }

    @Test
    fun `a name that would be stored empty is blank`() {
        for (name in listOf("\uFEFF", "\uFFFE", "\uFFFE\uFFFE", "\uFFFE\u2000", " \uFFFF \uFEFF", "\uD800")) {
            assertEquals("'$name'", setOf(FoodProblem.BlankName), draft(name = name).problems())
        }
    }

    @Test
    fun `a name has at most 200 characters as it is stored`() {
        // The second is a character of two units.
        for (name in listOf("a".repeat(200), "a".repeat(198) + "\uD83E\uDD5B", " \uFEFF" + "a".repeat(200) + " ")) {
            assertEquals("'$name'", none, draft(name = name).problems())
        }
        for (name in listOf("a".repeat(201), "a".repeat(199) + "\uD83E\uDD5B", "a".repeat(199) + " b")) {
            assertEquals("'$name'", setOf(FoodProblem.NameTooLong), draft(name = name).problems())
        }
    }

    @Test
    fun `every missing required value is reported at once`() {
        val empty = FoodDraft(" ", FoodBase.G100, null, Nutrients(emptyMap()), FoodOrigin.MANUAL)

        assertEquals(REQUIRED.map { FoodProblem.Missing(it) }.toSet() + FoodProblem.BlankName, empty.problems())
    }

    @Test
    fun `each required value is reported alone when it is the only one missing`() {
        for (nutrient in REQUIRED) {
            val food = draft().copy(nutrients = Nutrients(COMPLETE - nutrient))

            assertEquals("$nutrient", setOf(FoodProblem.Missing(nutrient)), food.problems())
        }
    }

    @Test
    fun `a required value of zero is known`() {
        val water = draft(*REQUIRED.map { it to 0.0 }.toTypedArray())

        assertEquals(none, water.problems())
    }

    @Test
    fun `per 100 g or 100 ml a weight is at most 100 and energy at most 900`() {
        for (base in PER_HUNDRED) {
            for (nutrient in Nutrient.entries) {
                assertEquals(limitOf(nutrient), base.limitFor(nutrient), 0.0)
            }
        }
    }

    @Test
    fun `a value at its limit passes and a value above it does not`() {
        for (base in PER_HUNDRED) {
            for (nutrient in Nutrient.entries) {
                val limit = limitOf(nutrient)

                assertEquals("$base $nutrient", none, draft(nutrient to limit, base = base).problems())
                assertEquals(
                    "$base $nutrient",
                    setOf(FoodProblem.AboveLimit(nutrient, limit)),
                    draft(nutrient to limit + 0.01, base = base).problems(),
                )
            }
        }
    }

    @Test
    fun `a sum that is exactly the limit in decimal is at the limit`() {
        val weights = listOf(94.9 + 0.2 + 4.9, 60.2 + 25.6 + 14.2, 37.6 + 56.2 + 6.2, 36.2 + 47.1 + 16.7)
        val energies = listOf(584.6 + 169.8 + 145.6, 755.1 + 35.2 + 109.7, 64.2 + 666.2 + 169.6)

        for (grams in weights) {
            assertEquals("$grams", none, draft(Nutrient.CARBS to grams).problems())
        }
        for (kcal in energies) {
            assertEquals("$kcal", none, draft(Nutrient.ENERGY to kcal).problems())
        }
    }

    @Test
    fun `per piece a value is at most 100 000`() {
        for (nutrient in Nutrient.entries) {
            assertEquals(PER_PIECE_LIMIT, FoodBase.PIECE.limitFor(nutrient), 0.0)
            val atLimit = draft(nutrient to PER_PIECE_LIMIT, base = FoodBase.PIECE)
            val above = draft(nutrient to PER_PIECE_LIMIT + 0.01, base = FoodBase.PIECE)

            assertEquals("$nutrient", none, atLimit.problems())
            assertEquals("$nutrient", setOf(FoodProblem.AboveLimit(nutrient, PER_PIECE_LIMIT)), above.problems())
        }
    }

    @Test
    fun `a value a rounding error above its limit is at the limit`() {
        val cake = draft(Nutrient.ENERGY to PER_PIECE_LIMIT.nextUp(), base = FoodBase.PIECE)

        assertEquals(none, cake.problems())
    }

    @Test
    fun `every value above its limit is reported`() {
        val food = draft(Nutrient.ENERGY to 901.0, Nutrient.SALT to 101.0)

        assertEquals(
            setOf(
                FoodProblem.AboveLimit(Nutrient.ENERGY, 900.0),
                FoodProblem.AboveLimit(Nutrient.SALT, 100.0),
            ),
            food.problems(),
        )
    }

    @Test
    fun `free sugar above total sugar is refused, per piece too`() {
        for (base in FoodBase.entries) {
            val food = draft(Nutrient.SUGAR to 10.0, Nutrient.FREE_SUGAR to 10.1, base = base)

            assertEquals("$base", setOf(FoodProblem.FreeSugarAboveSugar), food.problems())
        }
    }

    @Test
    fun `free sugar up to total sugar, or with one of the two unknown, is accepted`() {
        val foods =
            listOf(
                draft(Nutrient.SUGAR to 10.0, Nutrient.FREE_SUGAR to 10.0),
                draft(Nutrient.SUGAR to 10.0, Nutrient.FREE_SUGAR to 0.0),
                draft(Nutrient.SUGAR to 0.3, Nutrient.FREE_SUGAR to 0.1 + 0.2),
                draft(Nutrient.FREE_SUGAR to 50.0),
                draft(Nutrient.SUGAR to 50.0),
            )

        for (food in foods) {
            assertEquals("${food.nutrients}", none, food.problems())
        }
    }

    @Test
    fun `a barcode is absent or 8 to 14 digits`() {
        for (barcode in listOf(null, "12345678", "0000000000000", "12345678901234")) {
            assertEquals("$barcode", none, draft(barcode = barcode).problems())
        }
    }

    @Test
    fun `any other barcode is refused`() {
        val refused =
            listOf(
                "",
                "1234567",
                "123456789012345",
                "1234567a",
                " 12345678",
                "12345678 ",
                "12345678\n",
                "1234-5678",
                // Eight Arabic-Indic digits.
                "\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668",
                // Eight fullwidth digits.
                "\uFF11\uFF12\uFF13\uFF14\uFF15\uFF16\uFF17\uFF18",
            )

        for (barcode in refused) {
            assertEquals("'$barcode'", setOf(FoodProblem.InvalidBarcode), draft(barcode = barcode).problems())
        }
    }
}
