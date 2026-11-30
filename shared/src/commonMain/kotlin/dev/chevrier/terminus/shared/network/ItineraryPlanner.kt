package dev.chevrier.terminus.shared.network

import kotlin.math.cos
import kotlin.math.sqrt

/** A leg: one line, one direction, from stop `fromIndex` to stop `toIndex`. */
data class Leg(
    val line: Line,
    val direction: Direction,
    val fromIndex: Int,
    val toIndex: Int,
) {
    val fromStop: String get() = direction.stopIds[fromIndex]
    val toStop: String get() = direction.stopIds[toIndex]
    val stopIds: List<String> get() = direction.stopIds.subList(fromIndex, toIndex + 1)
    val stopCount: Int get() = toIndex - fromIndex
}

/**
 * Itinerary from A to B: one or more legs. Between two legs, you either stay at the
 * same station or walk to a nearby one ([walkCount]).
 */
data class Itinerary(val legs: List<Leg>) {
    val transfers: Int get() = legs.size - 1
    val stopCount: Int get() = legs.sumOf { it.stopCount }
    val walkCount: Int get() = legs.zipWithNext().count { (a, b) -> a.toStop != b.fromStop }
    val busLegs: Int get() = legs.count { it.line.mode == "bus" }

    /** Itinerary identity: lines, boarding and alighting stations. */
    val signature: String get() = legs.joinToString("|") { "${it.line.id}:${it.fromStop}>${it.toStop}" }

    /** Transfer stations (where each leg but the last ends). */
    val transferStops: List<String> get() = legs.dropLast(1).map { it.toStop }
}

/**
 * Timetable-free itinerary search in successive rounds (RAPTOR style):
 * round 0 = direct lines, round k = k transfers. Keeps the minimum number of
 * transfers found and, as variants, one more transfer.
 * Walking transfers are allowed between stations less than [walkRadiusM] meters apart.
 */
class ItineraryPlanner(private val index: NetworkIndex, private val walkRadiusM: Double = 250.0) {

    private class Label(val path: List<Leg>, val usedLines: Set<String>, val score: Int)

    private val neighbors: Map<String, List<String>> by lazy { buildNeighbors() }

    fun plan(from: String, to: String, maxTransfers: Int = 3, limit: Int = 8): List<Itinerary> {
        if (from == to || index.stop(from) == null || index.stop(to) == null) return emptyList()
        val results = mutableMapOf<String, Itinerary>()
        var minTransfers: Int? = null
        // Best number of transfers with which each station was reached.
        val reachedRound = mutableMapOf<String, Int>()
        var boarding: Map<String, List<Label>> = mapOf(from to listOf(Label(emptyList(), emptySet(), 0)))
        reachedRound[from] = -1

        for (round in 0..maxTransfers) {
            if (minTransfers != null && round > minTransfers + 1) break
            val arrivals = mutableMapOf<String, MutableList<Label>>()
            for ((stop, labels) in boarding) {
                for (label in labels) {
                    for (line in index.linesAt(stop)) {
                        if (line.id in label.usedLines) continue
                        for (direction in line.directions) {
                            val i = direction.stopIds.indexOf(stop)
                            if (i < 0) continue
                            for (j in i + 1 until direction.stopIds.size) {
                                val leg = Leg(line, direction, i, j)
                                val path = label.path + leg
                                val reached = direction.stopIds[j]
                                val score = label.score + leg.stopCount
                                if (reached == to) {
                                    val it = Itinerary(path)
                                    results.getOrPut(it.signature) { it }
                                    if (minTransfers == null) minTransfers = round
                                    break
                                }
                                if ((reachedRound[reached] ?: Int.MAX_VALUE) < round) continue
                                keepBest(arrivals.getOrPut(reached) { mutableListOf() }, Label(path, label.usedLines + line.id, score))
                            }
                        }
                    }
                }
            }
            // Boarding stations for the next round: this round's arrivals, plus stations within walking distance.
            val next = mutableMapOf<String, MutableList<Label>>()
            for ((stop, labels) in arrivals) {
                if (stop !in reachedRound) reachedRound[stop] = round
                labels.forEach { keepBest(next.getOrPut(stop) { mutableListOf() }, it) }
                for (near in neighbors[stop].orEmpty()) {
                    if ((reachedRound[near] ?: Int.MAX_VALUE) < round) continue
                    labels.forEach { keepBest(next.getOrPut(near) { mutableListOf() }, Label(it.path, it.usedLines, it.score + WALK_PENALTY)) }
                }
            }
            boarding = next
            if (boarding.isEmpty()) break
        }
        return results.values
            // No bus first (metro, tram, train), then fewer transfers, then shortest.
            .sortedWith(compareBy({ it.busLegs > 0 }, { it.transfers }, { it.busLegs }, { it.stopCount + WALK_PENALTY * it.walkCount }, { it.signature }))
            .take(limit)
    }

    private fun keepBest(list: MutableList<Label>, label: Label) {
        list += label
        list.sortBy { it.score }
        while (list.size > LABELS_PER_STOP) list.removeAt(list.lastIndex)
    }

    private fun buildNeighbors(): Map<String, List<String>> {
        val cell = 0.004 // about 300 to 450 m
        val grid = index.network.stops.groupBy { (it.lat / cell).toInt() to (it.lon / cell).toInt() }
        return index.network.stops.associate { s ->
            val (gx, gy) = (s.lat / cell).toInt() to (s.lon / cell).toInt()
            val near = (-1..1).flatMap { dx -> (-1..1).flatMap { dy -> grid[(gx + dx) to (gy + dy)].orEmpty() } }
                .filter { it.id != s.id && distanceM(s, it) <= walkRadiusM }
                .map { it.id }
            s.id to near
        }
    }

    companion object {
        /** A walking transfer "costs" as much as 3 stops in the ranking. */
        const val WALK_PENALTY = 3
        private const val LABELS_PER_STOP = 3

        fun distanceM(a: Stop, b: Stop): Double {
            val k = 111_320.0
            val dx = (b.lon - a.lon) * k * cos((a.lat + b.lat) / 2 * kotlin.math.PI / 180)
            val dy = (b.lat - a.lat) * k
            return sqrt(dx * dx + dy * dy)
        }
    }
}
