package dev.chevrier.terminus.shared

/*
 * Sample models and CSV schema: the single source of truth for columns
 * and formatting. The iOS app calls `toCsvRow()` for every row it writes.
 * Each CSV row is returned WITHOUT a trailing newline.
 */

private fun row(vararg fields: String): String = fields.joinToString(",")

private fun List<String>.checkSize(n: Int, file: String): List<String> {
    require(size == n) { "$file: expected $n columns, got $size ($this)" }
    return this
}

/** A GPS fix (CLLocation). Negative accuracies mean "invalid", as in iOS. */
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
            fun d(i: Int) = Fmt.parseDouble(f[i]) ?: error("$FILE_NAME: empty column ${HEADER[i]}")
            return LocationSample(d(0), d(1), d(2), d(3), d(4), d(5), d(6), d(7), d(8), d(9), Fmt.parseFlag(f[10]))
        }
    }
}

/** Core Motion deviceMotion: user acceleration (g), gravity (g), magnetic field (µT). */
data class MotionSample(
    val t: Double,
    val ax: Double, val ay: Double, val az: Double,
    val gx: Double, val gy: Double, val gz: Double,
    val mx: Double, val my: Double, val mz: Double,
    /** CMMagneticFieldCalibrationAccuracy: -1 uncalibrated, 0 low, 1 medium, 2 high. */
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
            fun d(i: Int) = Fmt.parseDouble(f[i]) ?: error("$FILE_NAME: empty column ${HEADER[i]}")
            return MotionSample(d(0), d(1), d(2), d(3), d(4), d(5), d(6), d(7), d(8), d(9), f[10].trim().toInt())
        }
    }
}

/** CMMotionActivity. `confidence`: 0 low, 1 medium, 2 high. */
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
                Fmt.parseDouble(f[0]) ?: error("$FILE_NAME: empty t"),
                b(1), b(2), b(3), b(4), b(5), b(6), f[7].trim().toInt(),
            )
        }
    }
}

/** CMAltimeter: relative altitude (m) and pressure (kPa). */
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
            fun d(i: Int) = Fmt.parseDouble(f[i]) ?: error("$FILE_NAME: empty column ${HEADER[i]}")
            return AltitudeSample(d(0), d(1), d(2))
        }
    }
}

/**
 * Ground truth marker placed by hand. The codes are frozen (file format);
 * the labels and hints are shown in the app.
 */
enum class MarkerKind(val code: String, val label: String, val hint: String) {
    MONTE("monte", "Boarded", "Doors close, you are on board"),
    A_QUAI("a_quai", "Stopped", "The vehicle comes to a stop at a station"),
    REPART("repart", "Departing", "The vehicle starts moving again"),
    DESCENDU("descendu", "Got off", "You have stepped off");

    companion object {
        fun fromCode(code: String): MarkerKind =
            entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("unknown marker: '$code'")
    }
}

/**
 * Location is empty (null) if no GPS fix has been received yet.
 * `mode` (a [TransportMode] code) is only set for [MarkerKind.MONTE]: the mode of the
 * vehicle being boarded, for trips with transfers (schema 3).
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
        /** Header of schemas 1 and 2 (without `mode`), still accepted when reading. */
        val LEGACY_HEADER = HEADER.dropLast(1)
        val csvHeader: String get() = HEADER.joinToString(",")

        fun fromCsv(f: List<String>): Marker {
            require(f.size == HEADER.size || f.size == LEGACY_HEADER.size) {
                "$FILE_NAME: expected ${HEADER.size} columns, got ${f.size} ($f)"
            }
            return Marker(
                Fmt.parseDouble(f[0]) ?: error("$FILE_NAME: empty t"),
                MarkerKind.fromCode(f[1].trim()),
                Fmt.parseDouble(f[2]), Fmt.parseDouble(f[3]), Fmt.parseDouble(f[4]),
                f.getOrNull(5)?.trim()?.ifEmpty { null },
            )
        }
    }
}

/**
 * Battery (UIDevice). `levelPct` is -100 when iOS does not know the level;
 * the reading is only accurate to 5 %. `state`: 0 unknown, 1 unplugged, 2 charging, 3 full.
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
                Fmt.parseDouble(f[0]) ?: error("$FILE_NAME: empty t"),
                Fmt.parseDouble(f[1]) ?: error("$FILE_NAME: empty level_pct"),
                f[2].trim().toInt(),
                Fmt.parseFlag(f[3]),
            )
        }
    }
}

/** Splits a CSV line (no field of the schema contains a comma). */
fun splitCsvLine(line: String): List<String> = line.trimEnd('\r').split(',')

/** Transport mode chosen at the start of a recording (and later of a trip). */
enum class TransportMode(val code: String, val label: String) {
    METRO("metro", "Metro"),
    TRAM("tram", "Tram"),
    BUS("bus", "Bus"),
    TRAIN("train", "Train"),
    FERRY("ferry", "Ferry"),
    CABLE("cable", "Funicular or cable car");

    companion object {
        fun fromCode(code: String): TransportMode =
            entries.firstOrNull { it.code == code } ?: throw IllegalArgumentException("unknown mode: '$code'")
    }
}
