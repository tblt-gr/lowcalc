---
id: SCAN-002
title: Product lookup on Open Food Facts
sprint: 2
release: v0.2.0
order: 9
area: scan
depends_on: [FOOD-001]
---

## Problem and scope

A scanned code unknown to the app is looked up on Open Food Facts. This is the only network access of the app. This ticket reads one product and turns it into values the app trusts.

Files: `core/domain` (`scan/`), `core/data` (`off/`, `di/OffModule.kt`, its own `AndroidManifest.xml` with `INTERNET`, `build.gradle.kts`, tests and fixtures), `gradle/libs.versions.toml` (OkHttp, its mock web server, kotlinx.serialization and its plugin), the root `build.gradle.kts`, `app/src/test/.../InstalledPackageTest.kt`.

Interface, under `io.github.tbltgr.lowcalc.core.domain.scan`:

```kotlin
data class ScannedProduct(val barcode: String, val name: String?, val base: FoodBase,
    val nutrients: Nutrients)
sealed interface ProductLookup {
    data class Found(val product: ScannedProduct) : ProductLookup
    data object NotFound : ProductLookup
    data object Offline : ProductLookup
    data object TimedOut : ProductLookup
    data object Unavailable : ProductLookup // 429, 5xx, other HTTP errors
    data object InvalidResponse : ProductLookup
}
interface ProductCatalog { suspend fun lookUp(barcode: String): ProductLookup }
```

Request: `GET https://world.openfoodfacts.org/api/v2/product/{barcode}.json?fields=code,product_name,product_name_fr,product_quantity_unit,nutriments`, header `User-Agent: LowCalc/<version name>`, nothing else about the user or the phone. The whole call lasts 10 s at most. Cancelling the coroutine cancels it. No automatic retry (the service allows 15 reads a minute per address). A code that is not 8 to 14 digits is `NotFound` without a request.

Reading the answer:

| Field | Becomes |
|---|---|
| `status` 0, with HTTP 200 or 404 | `NotFound` |
| `product_name_fr`, else `product_name`, trimmed | `name`; blank is null |
| `product_quantity_unit` = `ml` | base `ML100`, otherwise `G100` |
| `energy-kcal_100g` | energy. Kilojoules are not converted |
| `proteins_100g`, `carbohydrates_100g`, `fat_100g`, `fiber_100g`, `salt_100g`, `sugars_100g` | protein, carbs, fat, fibre, salt, sugar |

A value may be a number or a numeric string. Absent, unreadable, negative or above the limit of FOOD-001 (`limitFor`), it is left unknown. Free sugar is always unknown: it is never deduced.

Left out: the screens (SCAN-003), product images, sending anything to Open Food Facts, caching.

## Dependencies

FOOD-001, for the limits and `Nutrients`.

## Acceptance criteria

Tests are written first and fail, with a mock web server and made-up products. `./gradlew :core:data:testDebugUnitTest` runs them.

- [ ] One test per row of the table and per result of `ProductLookup`.
- [ ] A product without fibre has no fibre value; one with fibre 0 has 0.
- [ ] -1 g, 101 g, 901 kcal and `"abc"` are left unknown, the rest of the product is kept.
- [ ] No answer within the delay gives `TimedOut`; no route gives `Offline`; a truncated body or HTML with HTTP 200 gives `InvalidResponse`.
- [ ] The recorded request has the expected path and `User-Agent` and no cookie.
- [ ] `InstalledPackageTest` expects `INTERNET` and no other new permission.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- Unknown stays unknown: no default, no estimate.
- HTTPS only; no personal data is sent.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
