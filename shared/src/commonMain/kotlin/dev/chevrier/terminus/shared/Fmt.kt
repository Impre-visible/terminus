package dev.chevrier.terminus.shared

import kotlin.math.abs

/**
 * Number formatting for the CSV files, equivalent to the prototype's `String(format: "%.Nf")`:
 * decimal point, fixed number of decimals, round half up (in absolute value, on the
 * shortest decimal representation of the Double).
 * `nan`, `inf` and `-inf` are written like printf.
 */
object Fmt {
    /** Unix timestamp in seconds, 3 decimals. */
    fun time(t: Double): String = num(t, 3)

    fun num(value: Double, digits: Int): String {
        require(digits in 0..15) { "digits out of range: $digits" }
        if (value.isNaN()) return "nan"
        if (value.isInfinite()) return if (value > 0) "inf" else "-inf"
        val negative = value < 0.0 || (value == 0.0 && 1.0 / value < 0.0)
        val (intDigits, fracDigits) = decimalDigits(abs(value))

        // Digits to keep: integer part + `digits` decimals, then round.
        val frac = fracDigits.padEnd(digits + 1, '0')
        val kept = (intDigits + frac.substring(0, digits)).toCharArray()
        if (frac[digits] >= '5') {
            var i = kept.size - 1
            while (i >= 0) {
                if (kept[i] == '9') {
                    kept[i] = '0'
                    i--
                } else {
                    kept[i] = kept[i] + 1
                    break
                }
            }
            if (i < 0) return assemble(negative, "1" + kept.concatToString(), digits)
        }
        return assemble(negative, kept.concatToString(), digits)
    }

    private fun assemble(negative: Boolean, allDigits: String, digits: Int): String {
        val intPart = allDigits.substring(0, allDigits.length - digits).trimStart('0').ifEmpty { "0" }
        val fracPart = allDigits.substring(allDigits.length - digits)
        val sign = if (negative) "-" else ""
        return if (digits == 0) sign + intPart else "$sign$intPart.$fracPart"
    }

    /** Splits a positive Double into integer and fractional digits, without scientific notation. */
    private fun decimalDigits(v: Double): Pair<String, String> {
        val s = v.toString().lowercase()
        val ePos = s.indexOf('e')
        val mantissa = if (ePos >= 0) s.substring(0, ePos) else s
        val exponent = if (ePos >= 0) s.substring(ePos + 1).toInt() else 0
        val dot = mantissa.indexOf('.')
        val digits = mantissa.replace(".", "")
        val pointPos = (if (dot >= 0) dot else mantissa.length) + exponent
        return when {
            pointPos <= 0 -> "0" to ("0".repeat(-pointPos) + digits)
            pointPos >= digits.length -> (digits + "0".repeat(pointPos - digits.length)) to ""
            else -> digits.substring(0, pointPos) to digits.substring(pointPos)
        }
    }

    /** Lenient numeric field parsing: empty becomes null, `nan`/`inf` accepted. */
    fun parseDouble(field: String): Double? = when (val f = field.trim()) {
        "" -> null
        "nan" -> Double.NaN
        "inf" -> Double.POSITIVE_INFINITY
        "-inf" -> Double.NEGATIVE_INFINITY
        else -> f.toDouble()
    }

    fun flag(b: Boolean): String = if (b) "1" else "0"

    fun parseFlag(field: String): Boolean = when (field.trim()) {
        "1" -> true
        "0" -> false
        else -> throw IllegalArgumentException("expected a boolean (0/1): '$field'")
    }
}
