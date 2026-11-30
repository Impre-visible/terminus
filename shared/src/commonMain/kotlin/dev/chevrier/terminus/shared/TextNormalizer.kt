package dev.chevrier.terminus.shared

/** Shared text helpers (no platform dependency). */
object TextNormalizer {
    private const val ACCENTED = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿāăąćĉċčďēĕėęěĝğġģĥĩīĭįĵķĺļľńņňōŏőŕŗřśŝşšţťũūŭůűųŵŷźżž"
    private const val PLAIN = "aaaaaaceeeeiiiinooooouuuuyyaaaccccdeeeeegggghiiiijklllnnnooorrrssssttuuuuuuwyzzz"

    /** Removes accents from Latin letters; other characters are kept as is. */
    fun foldDiacritics(s: String): String = buildString(s.length) {
        for (c in s) {
            val i = ACCENTED.indexOf(c.lowercaseChar())
            append(if (i >= 0) PLAIN[i] else c)
        }
    }

    /** Search key: no accents, lowercase, punctuation replaced by single spaces. */
    fun searchKey(s: String): String =
        foldDiacritics(s).lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
