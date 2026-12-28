package io.github.tbltgr.lowcalc.core.domain

import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import kotlin.math.nextDown
import kotlin.math.nextUp

internal class Bounds(
    private val field: String,
    private val minimum: Double,
    private val maximum: Double,
    private val build: (Double) -> Unit,
) {
    fun assertAccepted() {
        build(minimum)
        build(maximum)
    }

    fun assertRejected() {
        val outside =
            listOf(
                minimum.nextDown(),
                maximum.nextUp(),
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY,
            )
        for (value in outside) {
            val error = assertThrows("$field = $value", IllegalArgumentException::class.java) { build(value) }
            assertTrue("message must name $field: ${error.message}", field in error.message.orEmpty())
        }
    }
}
