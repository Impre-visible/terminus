package dev.chevrier.terminus.shared.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Compact transit network, produced by `tools/gtfs` from an official GTFS feed.
 * A line has one or two directions, each being the ordered list of stops
 * of its most complete trip. Stops are grouped by station.
 */
@Serializable
data class Network(
    val id: String,
    val name: String,
    val city: String,
    val country: String,
    val source: Source,
    val generatedAt: String,
    val stops: List<Stop>,
    val lines: List<Line>,
    val formatVersion: Int = FORMAT_VERSION,
) {
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FORMAT_VERSION = 1
        private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

        fun fromJson(text: String): Network = json.decodeFromString(serializer(), text)
    }
}

/** Data origin; the attribution must be shown in the app (ODbL licenses, etc.). */
@Serializable
data class Source(
    val url: String,
    val license: String,
    val attribution: String,
)

@Serializable
data class Stop(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double,
)

/**
 * @param mode a [dev.chevrier.terminus.shared.TransportMode] code
 * @param color background color as `RRGGBB` (no #), `textColor` the text color.
 */
@Serializable
data class Line(
    val id: String,
    val shortName: String,
    val longName: String,
    val mode: String,
    val color: String,
    val textColor: String,
    val directions: List<Direction>,
)

@Serializable
data class Direction(
    val headsign: String,
    val stopIds: List<String>,
)
