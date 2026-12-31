package io.github.tbltgr.lowcalc.core.data.off

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import io.github.tbltgr.lowcalc.core.domain.scan.ScannedProduct
import io.github.tbltgr.lowcalc.core.domain.scan.cleanProductName
import io.github.tbltgr.lowcalc.core.domain.scan.scannedNutrients
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Free sugar is not there: it is never deduced. */
private val NUTRIMENTS =
    mapOf(
        Nutrient.ENERGY to "energy-kcal_100g",
        Nutrient.PROTEIN to "proteins_100g",
        Nutrient.CARBS to "carbohydrates_100g",
        Nutrient.FAT to "fat_100g",
        Nutrient.FIBER to "fiber_100g",
        Nutrient.SALT to "salt_100g",
        Nutrient.SUGAR to "sugars_100g",
    )

/** What a number written as a text may hold, which leaves out "NaN", "Infinity" and hexadecimal. */
private const val NUMBER_CHARACTERS = "0123456789.+-eE"

private val json = Json { ignoreUnknownKeys = true }

/**
 * The answer of the service, which anyone can edit. Each field is any JSON value, so that a bad one loses
 * nothing but itself.
 */
@Serializable
internal class OffAnswer(
    val code: JsonElement? = null,
    val status: JsonElement? = null,
    val product: OffProduct? = null,
) {
    val isNotFound: Boolean
        get() = status.content()?.toIntOrNull() == 0

    fun toLookup(barcode: String): ProductLookup =
        when {
            isNotFound -> {
                ProductLookup.NotFound
            }

            status.content()?.toIntOrNull() != 1 || product == null || !isAbout(barcode) -> {
                ProductLookup.InvalidResponse
            }

            else -> {
                ProductLookup.Found(product.toScannedProduct(barcode))
            }
        }

    /** The service pads a code with zeros, or removes some, up to its own length. */
    private fun isAbout(barcode: String) = code.content()?.trimStart('0') == barcode.trimStart('0')
}

@Serializable
internal class OffProduct(
    @SerialName("product_name") val name: JsonElement? = null,
    @SerialName("product_name_fr") val frenchName: JsonElement? = null,
    @SerialName("product_quantity_unit") val quantityUnit: JsonElement? = null,
    val nutriments: JsonElement? = null,
) {
    fun toScannedProduct(barcode: String): ScannedProduct {
        val base = if (quantityUnit.text() == "ml") FoodBase.ML100 else FoodBase.G100
        val fields = nutriments as? JsonObject
        val values =
            NUTRIMENTS
                .mapNotNull { (nutrient, field) -> fields?.get(field).number()?.let { nutrient to it } }
                .toMap()
        return ScannedProduct(
            barcode = barcode,
            name = frenchName.name() ?: name.name(),
            base = base,
            nutrients = base.scannedNutrients(values),
        )
    }
}

/** Null when [body] is not JSON of the expected shape. */
internal fun parseAnswer(body: String): OffAnswer? =
    try {
        json.decodeFromString<OffAnswer>(body)
    } catch (_: SerializationException) {
        null
    }

/** A text, a number, a boolean or "null" as written. Null for an object, an array or no field. */
private fun JsonElement?.content(): String? = (this as? JsonPrimitive)?.content

/** A JSON string only. */
private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonElement?.name(): String? = text()?.let(::cleanProductName)

/** A number, or a text that holds one, with a comma or a point. */
private fun JsonElement?.number(): Double? =
    content()
        ?.trim()
        ?.replace(',', '.')
        ?.takeIf { written -> written.all { it in NUMBER_CHARACTERS } }
        ?.toDoubleOrNull()
