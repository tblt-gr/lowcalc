package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import io.github.tbltgr.lowcalc.core.domain.scan.ScannedProduct
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How each field of an answer is read: the table of the ticket. */
@RunWith(RobolectricTestRunner::class)
class ProductReadingTest {
    @get:Rule
    val off = OffServer()

    private fun nutrients(fields: String): Nutrients = off.found(answer(""""nutriments":{$fields}""")).nutrients

    private fun name(fields: String): String? = off.found(answer(fields)).name

    private fun base(fields: String): FoodBase = off.found(answer(fields)).base

    @Test
    fun aProductIsRead() {
        val expected =
            ScannedProduct(
                barcode = BARCODE,
                name = "Flocons d’essai",
                base = FoodBase.G100,
                nutrients =
                    Nutrients(
                        mapOf(
                            Nutrient.ENERGY to 372.0,
                            Nutrient.PROTEIN to 13.4,
                            Nutrient.CARBS to 56.5,
                            Nutrient.FAT to 7.1,
                            Nutrient.FIBER to 9.5,
                            Nutrient.SALT to 0.025,
                            Nutrient.SUGAR to 1.2,
                        ),
                    ),
            )

        assertEquals(expected, off.found(fixture("found.json")))
    }

    @Test
    fun aStatusOfZeroIsNotFound() {
        for (code in listOf(200, 404)) {
            assertEquals(ProductLookup.NotFound, off.lookUp(fixture("not-found.json"), code))
        }
        assertEquals(ProductLookup.NotFound, off.lookUp("""{"code":"$BARCODE","status":"0"}"""))
    }

    @Test
    fun theFrenchNameComesFirstThenTheGeneralOne() {
        assertEquals("Essai", name(""""product_name":"Trial","product_name_fr":"Essai""""))
        assertEquals("Trial", name(""""product_name":"  Trial """"))
        assertEquals("Trial", name(""""product_name":"Trial","product_name_fr":"  """"))
        assertEquals("Trial", name(""""product_name":"Trial","product_name_fr":12"""))
    }

    @Test
    fun aNameThatIsBlankOrNotATextIsNone() {
        assertEquals(null, name(""""product_name":"""""))
        assertEquals(null, name(""""product_name":null,"product_name_fr":{"fr":"Essai"}"""))
        assertEquals(null, name(""""product_name":["Trial"],"product_name_fr":true"""))
        assertEquals(null, name(""))
    }

    @Test
    fun onlyMillilitresGiveAProductPerHundredMillilitres() {
        assertEquals(FoodBase.ML100, base(""""product_quantity_unit":"ml""""))
        assertEquals(FoodBase.G100, base(""""product_quantity_unit":"g""""))
        assertEquals(FoodBase.G100, base(""""product_quantity_unit":{"unit":"ml"}"""))
        assertEquals(FoodBase.G100, base(""""product_quantity_unit":null"""))
    }

    /** As the service does, the unit is given only when the quantity is asked for too. */
    @Test
    fun aDrinkIsReadPerHundredMillilitres() {
        off.web.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val drink = fixture("drink.json")
                    val asked =
                        "quantity" in
                            request.url
                                .queryParameter("fields")
                                .orEmpty()
                                .split(',')
                    val unit = """"product_quantity_unit": "ml","""
                    return MockResponse(body = if (asked) drink else drink.replace(unit, ""))
                }
            }

        val result = runBlocking { off.catalog().lookUp(BARCODE) }

        assertEquals(FoodBase.ML100, (result as ProductLookup.Found).product.base)
    }

    @Test
    fun aProductWithoutAUnitIsPerHundredGrams() {
        val product = off.found(fixture("no-unit.json"))

        assertEquals(FoodBase.G100, product.base)
        assertEquals("Test spread", product.name)
    }

    @Test
    fun aNameKeepsOnlyWhatCanBeSeen() {
        // The escapes are those of JSON: the answer holds the characters themselves.
        assertEquals("Essai lait", name(""""product_name":"\u200BEssai\r\nlait\u202E""""))
        assertEquals("Trial", name(""""product_name":"Trial","product_name_fr":"\u200B\u202E""""))
        assertEquals(null, name(""""product_name":"\u0000\u2066""""))
        assertEquals("a".repeat(200), name(""""product_name":"${"a".repeat(300)}""""))
    }

    @Test
    fun kilojoulesAreNotConverted() {
        assertEquals(Nutrients(emptyMap()), nutrients(""""energy_100g":1556,"energy-kj_100g":1556"""))
    }

    @Test
    fun aNumberMayBeWrittenAsAText() {
        for ((written, value) in listOf(
            """"12"""" to 12.0,
            """"12,5"""" to 12.5,
            """" 0.5 """" to 0.5,
            """"8e-06"""" to 8e-06,
            "8E-6" to 8e-06,
            "1e1" to 10.0,
            "0" to 0.0,
            """"0"""" to 0.0,
        )) {
            assertEquals(written, value, nutrients(""""fat_100g":$written""")[Nutrient.FAT])
        }
    }

    @Test
    fun anUnreadableValueIsUnknownAndTheRestIsKept() {
        val unreadable =
            listOf(
                """"abc"""",
                """""""",
                """"NaN"""",
                "NaN",
                """"Infinity"""",
                "1e999",
                """"0x1p3"""",
                """"12d"""",
                """"1.234,5"""",
                """"<0.5"""",
                """"12 g"""",
                "null",
                "true",
                """{"value":12}""",
                "[12]",
            )
        for (written in unreadable) {
            val product =
                off.found(
                    answer(""""product_name":"Essai","nutriments":{"fat_100g":$written,"salt_100g":1}"""),
                )

            assertEquals(written, Nutrients(mapOf(Nutrient.SALT to 1.0)), product.nutrients)
            assertEquals(written, "Essai", product.name)
        }
    }

    @Test
    fun aValueOutOfBoundsIsUnknownAndTheRestIsKept() {
        val read =
            nutrients(
                """"energy-kcal_100g":901,"proteins_100g":-1,"carbohydrates_100g":101,"fat_100g":"abc",
                "salt_100g":1,"fiber_100g":100""",
            )

        assertEquals(Nutrients(mapOf(Nutrient.SALT to 1.0, Nutrient.FIBER to 100.0)), read)
    }

    @Test
    fun aProductWithoutFibreHasNoneAndOneWithZeroHasZero() {
        assertEquals(null, nutrients(""""fat_100g":1""")[Nutrient.FIBER])
        assertEquals(0.0, nutrients(""""fiber_100g":0""")[Nutrient.FIBER])
    }

    @Test
    fun freeSugarIsNeverDeduced() {
        val read = nutrients(""""sugars_100g":0,"added-sugars_100g":0,"free-sugars_100g":0""")

        assertEquals(Nutrients(mapOf(Nutrient.SUGAR to 0.0)), read)
    }

    @Test
    fun valuesPerServingOrEstimatedAreNotUsed() {
        val product =
            off.found(
                answer(
                    """"nutriments":{"fat":3,"fat_serving":3,"fat_value":3},
                    "nutriments_estimated":{"fat_100g":3}""",
                ),
            )

        assertEquals(Nutrients(emptyMap()), product.nutrients)
    }

    @Test
    fun aProductWithoutReadableNutrimentsIsKept() {
        for (fields in listOf("", """,\"nutriments\":[]""", """,\"nutriments\":"none"""", ""","nutriments":null""")) {
            val product = off.found(answer(""""product_name":"Essai"${fields.replace("\\", "")}"""))

            assertEquals(fields, "Essai", product.name)
            assertEquals(fields, Nutrients(emptyMap()), product.nutrients)
        }
    }

    @Test
    fun leadingZerosDoNotMakeAnotherProduct() {
        // The service writes a code of 12 digits with 13, and one of 14 without its zero.
        for ((asked, answered) in listOf(
            "952000000001" to "0952000000001",
            "09520000000004" to BARCODE,
            "0000095200002" to "95200002",
        )) {
            val product = off.found("""{"code":"$answered","status":1,"product":{}}""", barcode = asked)

            assertEquals(asked, product.barcode)
        }
    }

    @Test
    fun anAnswerAboutAnotherCodeIsInvalid() {
        for (code in listOf(""""9520000000011"""", """"95200000000040"""", """""""", "null", "{}")) {
            val body = """{"code":$code,"status":1,"product":{}}"""

            assertEquals(code, ProductLookup.InvalidResponse, off.lookUp(body))
        }
        assertEquals(ProductLookup.InvalidResponse, off.lookUp("""{"status":1,"product":{}}"""))
    }

    @Test
    fun anAnswerThatIsNotTheExpectedJsonIsInvalid() {
        val bodies =
            listOf(
                "",
                "<!DOCTYPE html><html><body>Log in to the network</body></html>",
                "null",
                "[]",
                """"product not found"""",
                "{}",
                """{"code":"$BARCODE","product":{}}""",
                """{"code":"$BARCODE","status":2,"product":{}}""",
                """{"code":"$BARCODE","status":true,"product":{}}""",
                """{"code":"$BARCODE","status":{"id":1},"product":{}}""",
                """{"code":"$BARCODE","status":1}""",
                """{"code":"$BARCODE","status":1,"product":null}""",
                """{"code":"$BARCODE","status":1,"product":"none"}""",
                """{"code":"$BARCODE","status":1,"product":[]}""",
                """{"code":"$BARCODE","status":1,"product":{}""",
                answer(""""nutriments":""" + "[".repeat(100_000)),
            )
        for (body in bodies) {
            assertEquals(body.take(80), ProductLookup.InvalidResponse, off.lookUp(body))
        }
    }
}
