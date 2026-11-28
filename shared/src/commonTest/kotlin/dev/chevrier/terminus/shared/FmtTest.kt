package dev.chevrier.terminus.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FmtTest {
    @Test
    fun fixedDecimals() {
        assertEquals("1.500", Fmt.num(1.5, 3))
        assertEquals("45.7640430", Fmt.num(45.764043, 7))
        assertEquals("4.8357000", Fmt.num(4.8357, 7))
        assertEquals("12", Fmt.num(12.0, 0))
        assertEquals("0.0001", Fmt.num(0.0001, 4))
        assertEquals("0.0000", Fmt.num(0.00004, 4))
    }

    @Test
    fun rounding() {
        assertEquals("0.13", Fmt.num(0.126, 2))
        assertEquals("1.00", Fmt.num(0.999, 2))
        assertEquals("10.0", Fmt.num(9.96, 1))
        assertEquals("100", Fmt.num(99.5, 0))
        assertEquals("-2.35", Fmt.num(-2.345678, 2))
    }

    @Test
    fun unixTimeHasThreeDecimalsAndNoExponent() {
        assertEquals("1732780800.123", Fmt.time(1732780800.123))
        assertEquals("1732780800.000", Fmt.time(1732780800.0))
        assertEquals("1732780800.457", Fmt.time(1732780800.4567))
    }

    @Test
    fun largeAndTinyValuesNeverUseScientificNotation() {
        assertEquals("12345678901.00", Fmt.num(1.2345678901E10, 2))
        assertEquals("0.0000001", Fmt.num(1.0E-7, 7))
        assertEquals("0.00", Fmt.num(1.0E-20, 2))
    }

    @Test
    fun negativeValuesAsInIos() {
        // iOS renvoie -1 pour une vitesse ou une précision invalide.
        assertEquals("-1.00", Fmt.num(-1.0, 2))
        assertEquals("-1.0", Fmt.num(-1.0, 1))
        assertEquals("-0.0", Fmt.num(-0.04, 1))
        assertEquals("-100", Fmt.num(-100.0, 0))
    }

    @Test
    fun specialValuesLikePrintf() {
        assertEquals("nan", Fmt.num(Double.NaN, 2))
        assertEquals("inf", Fmt.num(Double.POSITIVE_INFINITY, 2))
        assertEquals("-inf", Fmt.num(Double.NEGATIVE_INFINITY, 2))
    }

    @Test
    fun parsing() {
        assertNull(Fmt.parseDouble(""))
        assertTrue(Fmt.parseDouble("nan")!!.isNaN())
        assertEquals(-1.0, Fmt.parseDouble("-1.00"))
        assertEquals(true, Fmt.parseFlag("1"))
        assertEquals(false, Fmt.parseFlag("0"))
    }
}
