package dev.chevrier.terminus.shared.trips

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Saved leg of a variant: line, boarding station, alighting station. */
@Serializable
data class LegRef(val lineId: String, val from: String, val to: String)

/** One way to make the trip, in the A to B direction (0, 1, 2 or more transfers). */
@Serializable
data class Variant(val legs: List<LegRef>) {
    /** The same variant in the B to A direction. */
    fun reversed(): Variant = Variant(legs.reversed().map { LegRef(it.lineId, it.to, it.from) })
}

/**
 * Usual trip. It covers both directions: `stopA` and `stopB` are not ordered,
 * detection will find the direction on its own.
 *
 * @param variants itineraries the user takes (A to B direction); detection
 *   will recognize the one of the day
 * @param lineId legacy format (a single direct line), read through [effectiveVariants]
 * @param alertStopsBefore 1 = alert at the stop before arrival
 * @param alertBeforeTransfer kept for compatibility: transfer alerts are now always on, before the
 *   last stop of every leg, with the same [alertStopsBefore] distance as the arrival alert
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
    val variants: List<Variant> = emptyList(),
    val alertBeforeTransfer: Boolean = true,
) {
    /** Variants, converting the legacy single-line format. */
    val effectiveVariants: List<Variant>
        get() = variants.ifEmpty { lineId?.let { listOf(Variant(listOf(LegRef(it, stopA, stopB)))) } ?: emptyList() }
}

/** One-off "alert me before this stop" alert. */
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

/** Local counters, only used to decide when to offer supporting the project (never sent). */
@Serializable
data class UsageStats(
    val opens: Int = 0,
    val donationOffered: Boolean = false,
)

/**
 * Donation prompt: only once, never on first launch, only when the app has
 * already been useful (at least one trip and [MIN_OPENS] opens).
 */
object DonationPolicy {
    const val MIN_OPENS = 5

    fun shouldOffer(data: AppData): Boolean =
        !data.stats.donationOffered && data.trips.isNotEmpty() && data.stats.opens >= MIN_OPENS
}

/**
 * All of the user's data, stored locally in a single JSON file
 * (no account, no server). Changes return a new copy.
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

        /** Missing or unreadable file: start from empty data instead of crashing. */
        fun fromJsonOrEmpty(text: String?): AppData =
            if (text.isNullOrBlank()) AppData() else runCatching { json.decodeFromString(serializer(), text) }.getOrDefault(AppData())

        fun empty(): AppData = AppData()
    }
}
