package dev.chevrier.terminus.shared.trips

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Trajet habituel. Il couvre les deux sens : `stopA` et `stopB` ne sont pas ordonnés,
 * la détection trouvera le sens toute seule.
 *
 * @param lineId ligne choisie à la création (null : n'importe quelle ligne directe)
 * @param alertStopsBefore 1 = prévenir à l'arrêt précédant l'arrivée
 */
@Serializable
data class Trip(
    val id: String,
    val name: String,
    val networkId: String,
    val stopA: String,
    val stopB: String,
    val lineId: String? = null,
    val alertStopsBefore: Int = 1,
    val active: Boolean = true,
    val createdAt: Double,
)

/** Alerte ponctuelle « préviens-moi avant tel arrêt ». */
@Serializable
data class OneShotAlert(
    val networkId: String,
    val stopId: String,
    val alertStopsBefore: Int = 1,
    val createdAt: Double,
)

@Serializable
data class UserSettings(
    val networkId: String? = null,
    val defaultAlertStopsBefore: Int = 1,
    val vibrate: Boolean = true,
)

/** Compteurs locaux, uniquement pour décider de proposer le soutien au projet (jamais envoyés). */
@Serializable
data class UsageStats(
    val opens: Int = 0,
    val donationOffered: Boolean = false,
)

/**
 * Invitation au don : une seule fois, jamais au premier lancement, seulement quand
 * l'appli a déjà servi (au moins un trajet et [MIN_OPENS] ouvertures).
 */
object DonationPolicy {
    const val MIN_OPENS = 5

    fun shouldOffer(data: AppData): Boolean =
        !data.stats.donationOffered && data.trips.isNotEmpty() && data.stats.opens >= MIN_OPENS
}

/**
 * Toutes les données de l'utilisateur, stockées en local dans un seul fichier JSON
 * (aucun compte, aucun serveur). Les modifications renvoient une nouvelle copie.
 */
@Serializable
data class AppData(
    val version: Int = VERSION,
    val trips: List<Trip> = emptyList(),
    val oneShot: OneShotAlert? = null,
    val settings: UserSettings = UserSettings(),
    val stats: UsageStats = UsageStats(),
) {
    fun recordOpen(): AppData = copy(stats = stats.copy(opens = stats.opens + 1))

    fun markDonationOffered(): AppData = copy(stats = stats.copy(donationOffered = true))

    fun upsert(trip: Trip): AppData =
        copy(trips = if (trips.any { it.id == trip.id }) trips.map { if (it.id == trip.id) trip else it } else trips + trip)

    fun remove(tripId: String): AppData = copy(trips = trips.filterNot { it.id == tripId })

    fun withOneShot(alert: OneShotAlert?): AppData = copy(oneShot = alert)

    fun withSettings(settings: UserSettings): AppData = copy(settings = settings)

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        const val VERSION = 1
        const val FILE_NAME = "terminus.json"
        private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

        /** Fichier absent ou illisible : on repart de données vides plutôt que de planter. */
        fun fromJsonOrEmpty(text: String?): AppData =
            if (text.isNullOrBlank()) AppData() else runCatching { json.decodeFromString(serializer(), text) }.getOrDefault(AppData())

        fun empty(): AppData = AppData()
    }
}
