package io.github.tbltgr.lowcalc.core.domain.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.math.nextDown
import kotlin.math.nextUp
import kotlin.random.Random

class DecimalTest {
    private fun assertParses(
        expected: DecimalInput,
        vararg texts: String,
    ) {
        for (text in texts) {
            assertEquals("'$text'", expected, parseDecimal(text))
        }
    }

    @Test
    fun `an empty input is empty, not zero`() {
        assertParses(DecimalInput.Empty, "", "   ", "\t", "\u00A0", "\u202F")
    }

    @Test
    fun `zero is a number`() {
        assertParses(DecimalInput.Number(0.0), "0", "00", "0,0", "0.00")
    }

    @Test
    fun `a comma and a point are the same separator`() {
        assertParses(DecimalInput.Number(0.3), "0,3", "0.3", "00,30", ",3", ".3")
        assertParses(DecimalInput.Number(1234.5), "1234,5", "1234.5")
    }

    @Test
    fun `a separator with digits on one side only is accepted`() {
        assertParses(DecimalInput.Number(5.0), "5", "5,", "5.")
        assertParses(DecimalInput.Number(0.5), ",5", ".5")
    }

    @Test
    fun `surrounding spaces are ignored, no-break spaces included`() {
        assertParses(DecimalInput.Number(12.5), " 12,5 ", "\u00A012,5\u202F", "\t12,5\n")
    }

    @Test
    fun `a sign, a letter, two separators or a lone separator are invalid`() {
        assertParses(
            DecimalInput.Invalid,
            "-1",
            "+1",
            "-0",
            "1e5",
            "1E-5",
            "NaN",
            "Infinity",
            "0x1p3",
            "1f",
            "5d",
            "5D",
            "a",
            "12g",
            "1,2,3",
            "1.2.3",
            "1,2.3",
            "1..2",
            ",,",
            ",",
            ".",
        )
    }

    @Test
    fun `inner spaces, other digits and other separators are invalid`() {
        assertParses(
            DecimalInput.Invalid,
            "1 000",
            "1\u00A0000",
            "1\u202F000,5",
            "1 ,5",
            "1_000",
            "1'000",
            "\u0661\u0662",
            "\uFF11\uFF12",
            "1\u066B5",
        )
    }

    @Test
    fun `a number too large for a value is invalid`() {
        assertParses(DecimalInput.Invalid, "1" + "0".repeat(400))
    }

    // An imported file can hold anything. The timeout is far above what a linear reading takes, even on a slow machine.
    @Test(timeout = 10_000)
    fun `a very long invalid input is read quickly`() {
        val digits = "1".repeat(200_000)

        assertParses(DecimalInput.Invalid, digits + "a", "$digits,${digits}a")
    }

    @Test
    fun `the editable form has a comma, no grouping and no trailing zero`() {
        val cases =
            listOf(
                0.0 to "0",
                -0.0 to "0",
                5.0 to "5",
                100.0 to "100",
                0.5 to "0,5",
                12.25 to "12,25",
                1234567.5 to "1234567,5",
                1e-7 to "0,0000001",
                1.5e-10 to "0,00000000015",
                1e7 to "10000000",
                1e22 to "1" + "0".repeat(22),
                0.1 + 0.2 to "0,30000000000000004",
            )

        for ((value, expected) in cases) {
            assertEquals("$value", expected, editableDecimal(value))
        }
    }

    @Test
    fun `the editable form reads back as the same value`() {
        val extremes =
            listOf(0.0, Double.MIN_VALUE, java.lang.Double.MIN_NORMAL, 0.1, 1.0, 1e-300, 1e23, 1e300, Double.MAX_VALUE)
        val random = Random(seed = 31)
        // Any bit pattern below the sign bit, then the sizes a food really has.
        val anywhere = List(20_000) { Double.fromBits(random.nextLong(0, Double.MAX_VALUE.toRawBits())) }
        val usual = List(20_000) { random.nextDouble(0.0, 1000.0) }
        val typed = List(10_000) { it / 100.0 }
        val neighbours = extremes.flatMap { listOf(it.nextDown(), it, it.nextUp()) }

        for (value in (neighbours + anywhere + usual + typed).filter { it >= 0 && it.isFinite() }) {
            assertEquals("$value", DecimalInput.Number(value), parseDecimal(editableDecimal(value)))
        }
    }

    @Test
    fun `a value that cannot be typed has no editable form`() {
        for (value in listOf(-1.0, -Double.MIN_VALUE, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows("$value", IllegalArgumentException::class.java) { editableDecimal(value) }
        }
    }
}
