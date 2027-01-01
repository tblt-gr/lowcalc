package io.github.tbltgr.lowcalc.core.domain.scan

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopLabelTest {
    @Test
    fun thirteenDigitsStartingWith02OrTwentyToTwentyNineAreAShopLabel() {
        val labels =
            listOf("0200000000000", "2000000000008", "2100000000000", "2512345678901", "2999999999999")

        labels.forEach { assertTrue(it, isShopLabel(it)) }
    }

    @Test
    fun theNumbersAroundThoseRangesIdentifyAProduct() {
        val products = listOf("0300000000000", "0100000000000", "1900000000000", "3000000000017", "9780000000002")

        products.forEach { assertFalse(it, isShopLabel(it)) }
    }

    // Its number has no room for a weight.
    @Test
    fun anEan8IsNeverOne() {
        listOf("20000004", "02000000", "29999999").forEach { assertFalse(it, isShopLabel(it)) }
    }
}
