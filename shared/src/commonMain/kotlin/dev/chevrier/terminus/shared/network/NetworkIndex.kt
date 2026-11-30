package dev.chevrier.terminus.shared.network

import dev.chevrier.terminus.shared.TextNormalizer
import dev.chevrier.terminus.shared.TransportMode

/** One way to go from `from` to `to`: a line, a direction and the stops traveled. */
data class LineOption(
    val line: Line,
    val direction: Direction,
    val fromIndex: Int,
    val toIndex: Int,
) {
    /** Number of stops between departure and arrival (arrival included). */
    val stopCount: Int get() = toIndex - fromIndex
    val stopIds: List<String> get() = direction.stopIds.subList(fromIndex, toIndex + 1)
}

/** Search index over a [Network]: stops by name, lines linking two stops. */
class NetworkIndex(val network: Network) {
    private val stopsById: Map<String, Stop> = network.stops.associateBy { it.id }
    private val linesById: Map<String, Line> = network.lines.associateBy { it.id }
    private val searchKeys: List<Pair<Stop, String>> = network.stops.map { it to TextNormalizer.searchKey(it.name) }
    private val linesByStop: Map<String, List<Line>> = buildMap<String, MutableList<Line>> {
        for (line in network.lines) {
            for (stopId in line.directions.flatMap { it.stopIds }.toSet()) {
                getOrPut(stopId) { mutableListOf() }.add(line)
            }
        }
    }

    fun stop(id: String): Stop? = stopsById[id]

    fun line(id: String): Line? = linesById[id]

    /** Lines serving a stop, metro and tram first. */
    fun linesAt(stopId: String): List<Line> = sortLines(linesByStop[stopId].orEmpty())

    /**
     * Stops whose name contains every word of the query (ignoring accents and case).
     * Names starting with the query come first.
     */
    fun searchStops(query: String, limit: Int = 30): List<Stop> {
        val q = TextNormalizer.searchKey(query)
        if (q.isEmpty()) return emptyList()
        val words = q.split(' ')
        return searchKeys
            .filter { (_, key) -> words.all { key.contains(it) } }
            .sortedWith(compareBy({ !it.second.startsWith(q) }, { it.second.length }, { it.second }))
            .take(limit)
            .map { it.first }
    }

    /**
     * Direct lines between two stops, in the a → b direction. For a round trip,
     * also call with the stops swapped.
     */
    fun linesBetween(from: String, to: String): List<LineOption> {
        if (from == to) return emptyList()
        val options = mutableListOf<LineOption>()
        for (line in linesByStop[from].orEmpty()) {
            for (direction in line.directions) {
                val i = direction.stopIds.indexOf(from)
                val j = direction.stopIds.indexOf(to)
                if (i >= 0 && j > i) options += LineOption(line, direction, i, j)
            }
        }
        return options.sortedWith(compareBy({ modeRank(it.line.mode) }, { it.stopCount }, { it.line.shortName }))
    }

    /** Itineraries from `from` to `to`, with as few transfers as possible (see [ItineraryPlanner]). */
    fun itineraries(from: String, to: String, maxTransfers: Int = 3, limit: Int = 8): List<Itinerary> =
        planner.plan(from, to, maxTransfers, limit)

    private val planner by lazy { ItineraryPlanner(this) }

    /** Resolves a saved leg: the direction of the line that goes from `from` to `to`. */
    fun resolveLeg(lineId: String, from: String, to: String): Leg? {
        val line = line(lineId) ?: return null
        for (direction in line.directions) {
            val i = direction.stopIds.indexOf(from)
            val j = direction.stopIds.indexOf(to)
            if (i >= 0 && j > i) return Leg(line, direction, i, j)
        }
        return null
    }

    private fun sortLines(lines: List<Line>): List<Line> =
        lines.sortedWith(compareBy({ modeRank(it.mode) }, { it.shortName.length }, { it.shortName }))

    private fun modeRank(mode: String): Int = when (mode) {
        TransportMode.METRO.code -> 0
        TransportMode.TRAM.code -> 1
        TransportMode.TRAIN.code -> 2
        TransportMode.CABLE.code -> 3
        TransportMode.BUS.code -> 4
        else -> 5
    }
}
