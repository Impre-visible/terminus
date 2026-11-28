package dev.chevrier.terminus.gtfs

import dev.chevrier.terminus.shared.TransportMode
import dev.chevrier.terminus.shared.network.Direction
import dev.chevrier.terminus.shared.network.Line
import dev.chevrier.terminus.shared.network.Network
import dev.chevrier.terminus.shared.network.Source
import dev.chevrier.terminus.shared.network.Stop
import java.io.File
import java.time.Instant
import java.util.zip.ZipFile
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sqrt

data class NetworkInfo(
    val id: String,
    val name: String,
    val city: String,
    val country: String,
    val source: Source,
)

/**
 * Convertit un GTFS (zip) en [Network] compact :
 * - une ligne par route GTFS ayant au moins un voyage ;
 * - par sens (`direction_id`), le voyage qui dessert le plus d'arrêts ;
 * - les quais d'une même station fusionnés (via `parent_station`, sinon même nom à moins de 400 m).
 */
class GtfsConverter(private val zip: File) {

    fun convert(info: NetworkInfo, modes: Set<String>? = null): Network = ZipFile(zip).use { z ->
        fun reader(name: String): CsvReader {
            val entry = z.entries().asSequence().firstOrNull { it.name.substringAfterLast('/') == name }
                ?: throw IllegalArgumentException("$name absent du GTFS")
            return CsvReader(z.getInputStream(entry).bufferedReader(Charsets.UTF_8))
        }

        // 1. Routes.
        val routes = mutableMapOf<String, RouteRow>()
        reader("routes.txt").let { r ->
            val id = r.col("route_id"); val short = r.col("route_short_name"); val long = r.col("route_long_name")
            val type = r.col("route_type"); val color = r.col("route_color"); val text = r.col("route_text_color")
            for (f in r.records()) {
                val mode = modeOf(f.at(type).toIntOrNull() ?: continue) ?: continue
                if (modes != null && mode !in modes) continue
                routes[f.at(id)] = RouteRow(f.at(id), f.at(short), f.at(long), mode, f.at(color), f.at(text))
            }
        }

        // 2. Voyages des routes retenues.
        val trips = mutableMapOf<String, TripRow>()
        reader("trips.txt").let { r ->
            val route = r.col("route_id"); val trip = r.col("trip_id"); val head = r.col("trip_headsign"); val dir = r.col("direction_id")
            for (f in r.records()) {
                val routeId = f.at(route)
                if (routeId !in routes) continue
                trips[f.at(trip)] = TripRow(routeId, f.at(dir).ifEmpty { "0" }, f.at(head))
            }
        }

        // 3. Premier passage sur stop_times : nombre d'arrêts par voyage.
        val counts = HashMap<String, Int>(trips.size * 2)
        reader("stop_times.txt").let { r ->
            val trip = r.col("trip_id")
            for (f in r.records()) {
                val t = f.at(trip)
                if (t in trips) counts[t] = (counts[t] ?: 0) + 1
            }
        }
        val chosen: Map<Pair<String, String>, String> = counts.entries
            .groupBy { trips.getValue(it.key).let { t -> t.routeId to t.directionId } }
            .mapValues { (_, list) -> list.maxWith(compareBy({ it.value }, { it.key })).key }
        val chosenTrips = chosen.values.toSet()

        // 4. Second passage : séquences d'arrêts des voyages retenus.
        val sequences = HashMap<String, MutableList<Pair<Int, String>>>()
        reader("stop_times.txt").let { r ->
            val trip = r.col("trip_id"); val stop = r.col("stop_id"); val seq = r.col("stop_sequence")
            for (f in r.records()) {
                val t = f.at(trip)
                if (t !in chosenTrips) continue
                sequences.getOrPut(t) { mutableListOf() } += (f.at(seq).toIntOrNull() ?: 0) to f.at(stop)
            }
        }

        // 5. Arrêts et regroupement en stations.
        val rawStops = mutableMapOf<String, RawStop>()
        reader("stops.txt").let { r ->
            val id = r.col("stop_id"); val name = r.col("stop_name"); val lat = r.col("stop_lat"); val lon = r.col("stop_lon")
            val parent = r.col("parent_station")
            for (f in r.records()) {
                rawStops[f.at(id)] = RawStop(
                    f.at(id), f.at(name), f.at(lat).toDoubleOrNull() ?: 0.0, f.at(lon).toDoubleOrNull() ?: 0.0, f.at(parent).ifEmpty { null },
                )
            }
        }
        val usedStopIds = sequences.values.flatten().map { it.second }.toSet()
        val stationOf = StationClusterer(rawStops).cluster(usedStopIds)

        // 6. Lignes.
        val lines = routes.values.mapNotNull { route ->
            val directions = listOf("0", "1").mapNotNull { dir ->
                val tripId = chosen[route.id to dir] ?: return@mapNotNull null
                val stations = sequences[tripId].orEmpty().sortedBy { it.first }
                    .mapNotNull { stationOf[it.second]?.id }
                    .fold(mutableListOf<String>()) { acc, s -> if (acc.lastOrNull() != s) acc += s; acc }
                if (stations.size < 2) return@mapNotNull null
                val last = stationOf.values.first { it.id == stations.last() }.name
                Direction(trips.getValue(tripId).headsign.ifEmpty { last }, stations)
            }
            if (directions.isEmpty()) {
                null
            } else {
                Line(
                    id = route.id,
                    shortName = route.shortName.ifEmpty { route.longName },
                    longName = route.longName,
                    mode = route.mode,
                    color = route.color.ifEmpty { defaultColor(route.mode) }.uppercase(),
                    textColor = route.textColor.ifEmpty { "FFFFFF" }.uppercase(),
                    directions = directions,
                )
            }
        }.sortedWith(compareBy({ it.mode }, { it.shortName.length }, { it.shortName }))

        val usedStations = lines.flatMap { l -> l.directions.flatMap { it.stopIds } }.toSet()
        val stops = stationOf.values.distinctBy { it.id }.filter { it.id in usedStations }
            .map { Stop(it.id, it.name, round5(it.lat), round5(it.lon)) }
            .sortedBy { it.name }

        Network(
            id = info.id,
            name = info.name,
            city = info.city,
            country = info.country,
            source = info.source,
            generatedAt = Instant.now().toString().substringBefore('.') + "Z",
            stops = stops,
            lines = lines,
        )
    }

    private data class RouteRow(val id: String, val shortName: String, val longName: String, val mode: String, val color: String, val textColor: String)
    private data class TripRow(val routeId: String, val directionId: String, val headsign: String)

    companion object {
        /** Types GTFS de base et étendus (https://gtfs.org/schedule/reference/#routestxt). */
        fun modeOf(type: Int): String? = when (type) {
            0, 5 -> TransportMode.TRAM
            1, 12 -> TransportMode.METRO
            2 -> TransportMode.TRAIN
            3, 11 -> TransportMode.BUS
            4 -> TransportMode.FERRY
            6, 7 -> TransportMode.CABLE
            in 100..199 -> TransportMode.TRAIN
            in 200..299, in 700..799, 800 -> TransportMode.BUS
            in 400..499 -> if (type == 403) TransportMode.TRAIN else TransportMode.METRO
            in 900..999 -> TransportMode.TRAM
            in 1000..1099, 1200 -> TransportMode.FERRY
            in 1300..1499 -> TransportMode.CABLE
            else -> null
        }?.code

        private fun defaultColor(mode: String) = when (mode) {
            TransportMode.METRO.code -> "1D4ED8"
            TransportMode.TRAM.code -> "7B2D8E"
            TransportMode.TRAIN.code -> "374151"
            else -> "4B5563"
        }

        private fun round5(v: Double) = round(v * 100_000) / 100_000
    }
}

data class RawStop(val id: String, val name: String, val lat: Double, val lon: Double, val parent: String?)

data class Station(val id: String, val name: String, val lat: Double, val lon: Double)

/** Regroupe les quais en stations : parent GTFS si présent, sinon même nom à moins de [radiusM] mètres. */
class StationClusterer(private val stops: Map<String, RawStop>, private val radiusM: Double = 400.0) {
    fun cluster(stopIds: Set<String>): Map<String, Station> {
        val result = mutableMapOf<String, Station>()
        val byName = mutableMapOf<String, MutableList<Cluster>>()
        for (id in stopIds.sorted()) {
            val stop = stops[id] ?: continue
            val parent = stop.parent?.let { stops[it] }
            if (parent != null) {
                result[id] = Station(parent.id, parent.name.ifEmpty { stop.name }, parent.lat, parent.lon)
                continue
            }
            val key = stop.name.lowercase()
            val clusters = byName.getOrPut(key) { mutableListOf() }
            val near = clusters.firstOrNull { distanceM(it.lat, it.lon, stop.lat, stop.lon) <= radiusM }
            val c = near ?: Cluster(stop.id, stop.name).also { clusters += it }
            c.add(stop)
            result[id] = Station(c.id, c.name, 0.0, 0.0)
        }
        // Coordonnées finales des stations fusionnées : centre des quais.
        val clusterById = byName.values.flatten().associateBy { it.id }
        return result.mapValues { (_, s) -> clusterById[s.id]?.let { Station(it.id, it.name, it.lat, it.lon) } ?: s }
    }

    private class Cluster(val id: String, val name: String) {
        private var n = 0
        var lat = 0.0; private set
        var lon = 0.0; private set
        fun add(s: RawStop) {
            n++
            lat += (s.lat - lat) / n
            lon += (s.lon - lon) / n
        }
    }

    companion object {
        fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val k = 111_320.0
            val dx = (lon2 - lon1) * k * cos(Math.toRadians((lat1 + lat2) / 2))
            val dy = (lat2 - lat1) * k
            return sqrt(dx * dx + dy * dy)
        }
    }
}
