package dev.chevrier.terminus.inspect

import dev.chevrier.terminus.shared.Recording
import java.util.Locale

data class Gap(val startRel: Double, val duration: Double)

data class Analysis(
    val name: String,
    val note: String?,
    val mode: String?,
    val start: Double?,
    val durationS: Double?,
    val counts: Map<String, Int>,
    val motionHz: Double?,
    val gpsGaps: List<Gap>,
    val markers: List<Pair<Double, String>>,
    val batteryStart: Double?,
    val batteryEnd: Double?,
)

object Report {
    const val GAP_THRESHOLD_S = 10.0

    fun analyze(r: Recording): Analysis {
        val allTimes = buildList {
            r.locations.forEach { add(it.t) }
            r.motion.forEach { add(it.t) }
            r.altitude.forEach { add(it.t) }
            r.markers.forEach { add(it.t) }
            r.battery.forEach { add(it.t) }
        }
        val start = r.meta?.start ?: allTimes.minOrNull()
        val end = r.meta?.end ?: allTimes.maxOrNull()
        val duration = if (start != null && end != null) end - start else null

        val motionHz = r.motion.takeIf { it.size >= 2 }?.let { (it.size - 1) / (it.last().t - it.first().t) }

        // Trous de GPS : entre le début et le premier point, entre deux points, puis jusqu'à la fin.
        val gaps = mutableListOf<Gap>()
        if (start != null) {
            // iOS livre parfois d'abord une position en cache datée d'avant le démarrage : ignorée.
            val times = listOf(start) + r.locations.map { it.t }.filter { it >= start } + listOfNotNull(end)
            times.zipWithNext().forEach { (a, b) ->
                if (b - a > GAP_THRESHOLD_S) gaps += Gap(a - start, b - a)
            }
        }

        val valid = r.battery.filter { it.levelPct >= 0 }
        return Analysis(
            name = r.name,
            note = r.meta?.note,
            mode = r.meta?.transportMode?.label,
            start = start,
            durationS = duration,
            counts = linkedMapOf(
                "locations" to r.locations.size,
                "motion" to r.motion.size,
                "activity" to r.activity.size,
                "altitude" to r.altitude.size,
                "markers" to r.markers.size,
                "battery" to r.battery.size,
            ),
            motionHz = motionHz,
            gpsGaps = gaps,
            markers = r.markers.map { m ->
                (m.t - (start ?: m.t)) to (m.kind.label + (m.transportMode?.let { " (${it.label})" } ?: ""))
            },
            batteryStart = valid.firstOrNull()?.levelPct,
            batteryEnd = valid.lastOrNull()?.levelPct,
        )
    }

    fun render(a: Analysis): String = buildString {
        fun f(v: Double, d: Int = 1) = String.format(Locale.ROOT, "%.${d}f", v)
        appendLine("Enregistrement : ${a.name}")
        a.note?.let { appendLine("Trajet         : $it") }
        a.mode?.let { appendLine("Mode           : $it") }
        appendLine("Durée          : ${a.durationS?.let { clock(it) } ?: "inconnue"}")
        appendLine()
        appendLine("Échantillons")
        a.counts.forEach { (k, v) -> appendLine("  ${k.padEnd(10)} $v") }
        appendLine("  fréquence motion réelle : ${a.motionHz?.let { f(it, 2) + " Hz" } ?: "-"}")
        appendLine()
        appendLine("Trous de GPS > ${GAP_THRESHOLD_S.toInt()} s : ${a.gpsGaps.size}")
        a.gpsGaps.forEach { appendLine("  à ${clock(it.startRel)}  pendant ${f(it.duration)} s") }
        appendLine()
        appendLine("Marqueurs : ${a.markers.size}")
        a.markers.forEach { (t, label) -> appendLine("  ${clock(t)}  $label") }
        appendLine()
        val bs = a.batteryStart
        val be = a.batteryEnd
        if (bs != null && be != null) {
            appendLine("Batterie : ${f(bs, 0)} % -> ${f(be, 0)} %, consommé ${f(bs - be, 0)} % (précision iOS : 5 %)")
        } else {
            appendLine("Batterie : inconnue")
        }
    }

    /** Durée relative en m:ss.s */
    fun clock(seconds: Double): String {
        val sign = if (seconds < 0) "-" else ""
        val abs = kotlin.math.abs(seconds)
        val m = (abs / 60).toInt()
        val s = abs - m * 60
        return "$sign$m:" + String.format(Locale.ROOT, "%04.1f", s)
    }
}
