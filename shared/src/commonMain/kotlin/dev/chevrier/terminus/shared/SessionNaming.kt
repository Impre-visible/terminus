package dev.chevrier.terminus.shared

/** Recording folder naming: `yyyy-MM-dd_HH-mm-ss_<slug>`. */
object SessionNaming {
    const val SLUG_MAX = 40

    /**
     * Same as the prototype: accents removed, lowercase, any character that is
     * neither a letter nor a digit becomes `-`, truncated to 40 characters.
     */
    fun slug(note: String): String =
        TextNormalizer.foldDiacritics(note).lowercase()
            .map { if (it.isLetterOrDigit()) it else '-' }
            .joinToString("")
            .take(SLUG_MAX)

    /** @param timestamp local date already formatted as `yyyy-MM-dd_HH-mm-ss`. */
    fun folderName(timestamp: String, note: String): String {
        val s = slug(note)
        return if (s.isEmpty()) timestamp else "${timestamp}_$s"
    }
}
