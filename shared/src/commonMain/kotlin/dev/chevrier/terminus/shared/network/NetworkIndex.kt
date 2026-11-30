package dev.chevrier.terminus.shared.network

import dev.chevrier.terminus.shared.TextNormalizer
import dev.chevrier.terminus.shared.TransportMode

/** Une façon d'aller de `from` à `to` : une ligne, une direction et les arrêts parcourus. */
data class LineOption(
    val line: Line,
    val direction: Direction,
    val fromIndex: Int,
    val toIndex: Int,
) {
    /** Nombre d'arrêts entre le départ et l'arrivée (l'arrivée comprise). */
    val stopCount: Int get() = toIndex - fromIndex
    val stopIds: List<String> get() = direction.stopIds.subList(fromIndex, toIndex + 1)
}

/** Index de recherche sur un [Network] : arrêts par nom, lignes qui relient deux arrêts. */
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

    /** Lignes qui desservent un arrêt, métro et tram d'abord. */
    fun linesAt(stopId: String): List<Line> = sortLines(linesByStop[stopId].orEmpty())

    /**
     * Arrêts dont le nom contient tous les mots de la requête (sans accents ni casse).
     * Les noms qui commencent par la requête passent en premier.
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
     * Lignes directes entre deux arrêts, dans le sens a → b. Pour un trajet aller-retour,
     * appeler aussi avec les arrêts inversés.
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

    /** Itinéraires de `from` à `to`, avec le moins de correspondances possible (voir [ItineraryPlanner]). */
    fun itineraries(from: String, to: String, maxTransfers: Int = 3, limit: Int = 8): List<Itinerary> =
        planner.plan(from, to, maxTransfers, limit)

    private val planner by lazy { ItineraryPlanner(this) }

    /** Retrouve un tronçon enregistré : la direction de la ligne qui va de `from` à `to`. */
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
