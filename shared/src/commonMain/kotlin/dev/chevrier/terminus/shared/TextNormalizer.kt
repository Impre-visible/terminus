package dev.chevrier.terminus.shared

/** Outils de texte communs (sans dépendance à la plateforme). */
object TextNormalizer {
    private const val ACCENTED = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿāăąćĉċčďēĕėęěĝğġģĥĩīĭįĵķĺļľńņňōŏőŕŗřśŝşšţťũūŭůűųŵŷźżž"
    private const val PLAIN = "aaaaaaceeeeiiiinooooouuuuyyaaaccccdeeeeegggghiiiijklllnnnooorrrssssttuuuuuuwyzzz"

    /** Retire les accents des lettres latines ; les autres caractères sont gardés tels quels. */
    fun foldDiacritics(s: String): String = buildString(s.length) {
        for (c in s) {
            val i = ACCENTED.indexOf(c.lowercaseChar())
            append(if (i >= 0) PLAIN[i] else c)
        }
    }

    /** Clé de recherche : sans accents, minuscules, ponctuation remplacée par des espaces uniques. */
    fun searchKey(s: String): String =
        foldDiacritics(s).lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
