package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import io.github.tbltgr.lowcalc.core.domain.scan.ScannedProduct

internal const val SCANNED = "3000000000017"

/** A product per 100 g, with neither fibre nor salt. */
internal fun product(
    code: String = SCANNED,
    name: String? = "Muesli",
    base: FoodBase = FoodBase.G100,
    vararg values: Pair<Nutrient, Double> =
        arrayOf(
            Nutrient.ENERGY to 370.0,
            Nutrient.PROTEIN to 10.5,
            Nutrient.CARBS to 62.0,
            Nutrient.FAT to 7.0,
            Nutrient.SUGAR to 21.0,
        ),
) = ScannedProduct(code, name, base, Nutrients(values.toMap()))

internal fun found(product: ScannedProduct = product()) = ProductLookup.Found(product)

/** A form with a fake repository and catalog, and what a scan does to it. */
abstract class FoodScanSupport : FoodFormViewModelSupport() {
    internal val catalog = FakeCatalog()

    internal fun newScanForm(
        repository: FakeFormRepository,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = FoodFormViewModel(repository, catalog, handle)

    /** As the route of the whole scan opens it. */
    internal fun scanFlow(
        repository: FakeFormRepository,
        handle: SavedStateHandle = SavedStateHandle(mapOf("scan" to true)),
    ) = FoodFormViewModel(repository, catalog, handle)

    /** Opens the camera and has it read [code]. */
    internal fun FoodFormViewModel.read(code: String = SCANNED) = answer(ScanResult.Code(code))

    internal fun FoodFormViewModel.answer(result: ScanResult) {
        scan.start()
        scan.scanned(result)
    }
}
