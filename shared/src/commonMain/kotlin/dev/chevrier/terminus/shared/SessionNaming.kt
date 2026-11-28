package dev.chevrier.terminus.shared

/** Nommage des dossiers d'enregistrement : `yyyy-MM-dd_HH-mm-ss_<slug>`. */
object SessionNaming {
    const val SLUG_MAX = 40

    /**
     * Équivalent du prototype : suppression des accents, minuscules, tout caractère
     * qui n'est ni lettre ni chiffre devient `-`, tronqué à 40 caractères.
     */
    fun slug(note: String): String =
        foldDiacritics(note).lowercase()
            .map { if (it.isLetterOrDigit()) it else '-' }
            .joinToString("")
            .take(SLUG_MAX)

    /** @param timestamp date locale déjà formatée en `yyyy-MM-dd_HH-mm-ss`. */
    fun folderName(timestamp: String, note: String): String {
        val s = slug(note)
        return if (s.isEmpty()) timestamp else "${timestamp}_$s"
    }

    private const val ACCENTED = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿāăąćĉċčďēĕėęěĝğġģĥĩīĭįĵķĺļľńņňōŏőŕŗřśŝşšţťũūŭůűųŵŷźżž"
    private const val PLAIN = "aaaaaaceeeeiiiinooooouuuuyyaaaccccdeeeeegggghiiiijklllnnnooorrrssssttuuuuuuwyzzz"

    private fun foldDiacritics(s: String): String = buildString(s.length) {
        for (c in s) {
            val lower = c.lowercaseChar()
            val i = ACCENTED.indexOf(lower)
            append(if (i >= 0) PLAIN[i] else c)
        }
    }
}
