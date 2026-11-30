package dev.chevrier.terminus.shared

/*
 * Modèles d'échantillons et schéma CSV : source de vérité unique des colonnes
 * et du formatage. L'appli iOS appelle `toCsvRow()` pour chaque ligne écrite.
 * Chaque ligne CSV est renvoyée SANS saut de ligne final.
 */

private fun row(vararg fields: String): String = fields.joinToString(",")

private fun List<String>.checkSize(n: Int, file: String): List<String> {
    require(size == n) { "$file : $n colonnes attendues, $size reçues ($this)" }
    return this
}

/** Une position GPS (CLLocation). Les précisions négatives signifient « invalide », comme dans iOS. */
data class LocationSample(
    val t: Double,
    val lat: Double,
    val lon: Double,
    val hAcc: Double,
    val alt: Double,
    val vAcc: Double,
    val speed: Double,
    val speedAcc: Double,
    val course: Double,
    val courseAcc: Double,
    val stationary: Boolean,
) {
    fun toCsvRow(): String = row(
        Fmt.time(t),
        Fmt.num(lat, 7), Fmt.num(lon, 7), Fmt.num(hAcc, 1),
        Fmt.num(alt, 1), Fmt.num(vAcc, 1),
        Fmt.num(speed, 2), Fmt.num(speedAcc, 2),
        Fmt.num(course, 1), Fmt.num(courseAcc, 1),
        Fmt.flag(stationary),
    )

    companion object {
        const val FILE_NAME = "locations.csv"
        val HEADER = listOf(
            "t", "lat", "lon", "h_acc", "alt", "v_acc",
            "speed", "speed_acc", "course", "course_acc", "stationary",
        )
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): LocationSample {
            f.checkSize(HEADER.size, FILE_NAME)
            fun d(i: Int) = Fmt.parseDouble(f[i]) ?: error("$FILE_NAME : colonne ${HEADER[i]} vide")
            return LocationSample(d(0), d(1), d(2), d(3), d(4), d(5), d(6), d(7), d(8), d(9), Fmt.parseFlag(f[10]))
        }
    }
}

/** Core Motion deviceMotion : accélération utilisateur (g), gravité (g), champ magnétique (µT). */
data class MotionSample(
    val t: Double,
    val ax: Double, val ay: Double, val az: Double,
    val gx: Double, val gy: Double, val gz: Double,
    val mx: Double, val my: Double, val mz: Double,
    /** CMMagneticFieldCalibrationAccuracy : -1 non calibré, 0 faible, 1 moyen, 2 haut. */
    val magAcc: Int,
) {
    fun toCsvRow(): String = row(
        Fmt.time(t),
        Fmt.num(ax, 4), Fmt.num(ay, 4), Fmt.num(az, 4),
        Fmt.num(gx, 4), Fmt.num(gy, 4), Fmt.num(gz, 4),
        Fmt.num(mx, 2), Fmt.num(my, 2), Fmt.num(mz, 2),
        magAcc.toString(),
    )

    companion object {
        const val FILE_NAME = "motion.csv"
        val HEADER = listOf("t", "ax", "ay", "az", "gx", "gy", "gz", "mx", "my", "mz", "mag_acc")
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): MotionSample {
            f.checkSize(HEADER.size, FILE_NAME)
            fun d(i: Int) = Fmt.parseDouble(f[i]) ?: error("$FILE_NAME : colonne ${HEADER[i]} vide")
            return MotionSample(d(0), d(1), d(2), d(3), d(4), d(5), d(6), d(7), d(8), d(9), f[10].trim().toInt())
        }
    }
}

/** CMMotionActivity. `confidence` : 0 faible, 1 moyenne, 2 haute. */
data class ActivitySample(
    val t: Double,
    val stationary: Boolean,
    val walking: Boolean,
    val running: Boolean,
    val automotive: Boolean,
    val cycling: Boolean,
    val unknown: Boolean,
    val confidence: Int,
) {
    fun toCsvRow(): String = row(
        Fmt.time(t),
        Fmt.flag(stationary), Fmt.flag(walking), Fmt.flag(running),
        Fmt.flag(automotive), Fmt.flag(cycling), Fmt.flag(unknown),
        confidence.toString(),
    )

    companion object {
        const val FILE_NAME = "activity.csv"
        val HEADER = listOf("t", "stationary", "walking", "running", "automotive", "cycling", "unknown", "confidence")
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): ActivitySample {
            f.checkSize(HEADER.size, FILE_NAME)
            fun b(i: Int) = Fmt.parseFlag(f[i])
            return ActivitySample(
                Fmt.parseDouble(f[0]) ?: error("$FILE_NAME : t vide"),
                b(1), b(2), b(3), b(4), b(5), b(6), f[7].trim().toInt(),
            )
        }
    }
}

/** CMAltimeter : altitude relative (m) et pression (kPa). */
data class AltitudeSample(
    val t: Double,
    val relAltM: Double,
    val pressureKpa: Double,
) {
    fun toCsvRow(): String = row(Fmt.time(t), Fmt.num(relAltM, 2), Fmt.num(pressureKpa, 4))

    companion object {
        const val FILE_NAME = "altitude.csv"
        val HEADER = listOf("t", "rel_alt_m", "pressure_kpa")
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): AltitudeSample {
            f.checkSize(HEADER.size, FILE_NAME)
            fun d(i: Int) = Fmt.parseDouble(f[i]) ?: error("$FILE_NAME : colonne ${HEADER[i]} vide")
            return AltitudeSample(d(0), d(1), d(2))
        }
    }
}

/**
 * Marqueur de vérité terrain posé à la main. Les codes sont figés (format de fichier) ;
 * les libellés et les aides s'affichent dans l'appli.
 */
enum class MarkerKind(val code: String, val label: String, val hint: String) {
    MONTE("monte", "Monté", "Les portes se ferment, tu es dedans"),
    A_QUAI("a_quai", "À l'arrêt", "Le véhicule s'immobilise à une station"),
    REPART("repart", "Repart", "Le véhicule redémarre"),
    DESCENDU("descendu", "Descendu", "Tu as posé le pied dehors");

    companion object {
        fun fromCode(code: String): MarkerKind =
            entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("marqueur inconnu : '$code'")
    }
}

/**
 * Position vide (null) si aucun point GPS n'a encore été reçu.
 * `mode` (code de [TransportMode]) n'est renseigné que pour [MarkerKind.MONTE] : le mode du
 * véhicule dans lequel on monte, pour les trajets avec correspondances (schéma 3).
 */
data class Marker(
    val t: Double,
    val kind: MarkerKind,
    val lat: Double?,
    val lon: Double?,
    val hAcc: Double?,
    val mode: String? = null,
) {
    fun toCsvRow(): String = row(
        Fmt.time(t),
        kind.code,
        lat?.let { Fmt.num(it, 7) } ?: "",
        lon?.let { Fmt.num(it, 7) } ?: "",
        hAcc?.let { Fmt.num(it, 1) } ?: "",
        mode ?: "",
    )

    val transportMode: TransportMode? get() = mode?.let { TransportMode.fromCode(it) }

    companion object {
        const val FILE_NAME = "markers.csv"
        val HEADER = listOf("t", "kind", "lat", "lon", "h_acc", "mode")
        /** En-tête des schémas 1 et 2 (sans `mode`), toujours accepté en lecture. */
        val LEGACY_HEADER = HEADER.dropLast(1)
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): Marker {
            require(f.size == HEADER.size || f.size == LEGACY_HEADER.size) {
                "$FILE_NAME : ${HEADER.size} colonnes attendues, ${f.size} reçues ($f)"
            }
            return Marker(
                Fmt.parseDouble(f[0]) ?: error("$FILE_NAME : t vide"),
                MarkerKind.fromCode(f[1].trim()),
                Fmt.parseDouble(f[2]), Fmt.parseDouble(f[3]), Fmt.parseDouble(f[4]),
                f.getOrNull(5)?.trim()?.ifEmpty { null },
            )
        }
    }
}

/**
 * Batterie (UIDevice). `levelPct` vaut -100 si iOS ne connaît pas le niveau ;
 * la mesure n'est précise qu'à 5 % près. `state` : 0 inconnu, 1 sur batterie, 2 en charge, 3 pleine.
 */
data class BatterySample(
    val t: Double,
    val levelPct: Double,
    val state: Int,
    val lowPower: Boolean,
) {
    fun toCsvRow(): String = row(Fmt.time(t), Fmt.num(levelPct, 0), state.toString(), Fmt.flag(lowPower))

    companion object {
        const val FILE_NAME = "battery.csv"
        val HEADER = listOf("t", "level_pct", "state", "low_power")
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): BatterySample {
            f.checkSize(HEADER.size, FILE_NAME)
            return BatterySample(
                Fmt.parseDouble(f[0]) ?: error("$FILE_NAME : t vide"),
                Fmt.parseDouble(f[1]) ?: error("$FILE_NAME : level_pct vide"),
                f[2].trim().toInt(),
                Fmt.parseFlag(f[3]),
            )
        }
    }
}

/** Découpe une ligne CSV (aucun champ du schéma ne contient de virgule). */
fun splitCsvLine(line: String): List<String> = line.trimEnd('\r').split(',')

/** Mode de transport choisi au début d'un enregistrement (et plus tard d'un trajet). */
enum class TransportMode(val code: String, val label: String) {
    METRO("metro", "Métro"),
    TRAM("tram", "Tram"),
    BUS("bus", "Bus"),
    TRAIN("train", "Train"),
    FERRY("ferry", "Bateau"),
    CABLE("cable", "Funiculaire ou câble");

    companion object {
        fun fromCode(code: String): TransportMode =
            entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("mode inconnu : '$code'")
    }
}
