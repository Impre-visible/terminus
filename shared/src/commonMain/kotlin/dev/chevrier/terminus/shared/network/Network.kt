package dev.chevrier.terminus.shared.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Réseau de transport compact, produit par `tools/gtfs` à partir d'un GTFS officiel.
 * Une ligne a une ou deux directions, chacune étant la liste ordonnée des arrêts
 * de son parcours le plus complet. Les arrêts sont regroupés par station.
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

/** Origine des données ; l'attribution doit être affichée dans l'appli (licences ODbL, etc.). */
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
 * @param mode code de [dev.chevrier.terminus.shared.TransportMode]
 * @param color couleur de fond au format `RRGGBB` (sans #), `textColor` celle du texte.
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
