package dev.chevrier.terminus.app

import dev.chevrier.terminus.R
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.chevrier.terminus.shared.network.Line
import dev.chevrier.terminus.shared.network.Itinerary
import dev.chevrier.terminus.shared.network.Network
import dev.chevrier.terminus.shared.network.NetworkIndex
import dev.chevrier.terminus.shared.network.Stop
import dev.chevrier.terminus.shared.trips.AppData
import dev.chevrier.terminus.shared.trips.DonationPolicy
import dev.chevrier.terminus.shared.trips.OneShotAlert
import dev.chevrier.terminus.shared.trips.Trip
import dev.chevrier.terminus.shared.trips.itinerariesOf
import dev.chevrier.terminus.shared.trips.toVariant
import java.io.File
import java.util.UUID

/**
 * App state: bundled network (assets/fr-lyon-tcl.json) and user data
 * stored locally in filesDir/terminus.json (AppData format shared with iOS).
 */
class AppStore private constructor(private val context: Context) {
    companion object {
        @Volatile private var instance: AppStore? = null

        /** Single store shared by the activity and the trip service. */
        fun get(context: Context): AppStore =
            instance ?: synchronized(this) { instance ?: AppStore(context.applicationContext).also { instance = it } }
    }

    private val file = File(context.filesDir, AppData.FILE_NAME)

    var data by mutableStateOf(AppData.fromJsonOrEmpty(file.takeIf { it.exists() }?.readText()))
        private set

    val network: Network? = runCatching {
        context.assets.open("fr-lyon-tcl.json").bufferedReader().use { Network.fromJson(it.readText()) }
    }.getOrNull()

    val index: NetworkIndex? = network?.let { NetworkIndex(it) }

    init {
        save(data.recordOpen())
    }

    val trips: List<Trip> get() = data.trips

    /** True only once, after the app has been used for a while (rule shared with iOS). */
    val shouldOfferDonation: Boolean get() = DonationPolicy.shouldOffer(data)

    fun markDonationOffered() = save(data.markDonationOffered())
    val networkId: String get() = network?.id ?: ""

    private fun save(new: AppData) {
        data = new
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(new.toJson())
        tmp.renameTo(file)
    }

    fun upsert(trip: Trip) = save(data.upsert(trip))
    fun delete(trip: Trip) = save(data.remove(trip.id))
    fun deleteAll() = save(AppData().withSettings(data.settings))

    fun update(
        trip: Trip,
        active: Boolean = trip.active,
        alertStopsBefore: Int = trip.alertStopsBefore,
        alertBeforeTransfer: Boolean = trip.alertBeforeTransfer,
    ) = upsert(trip.copy(active = active, alertStopsBefore = alertStopsBefore, alertBeforeTransfer = alertBeforeTransfer))

    fun newTrip(
        name: String,
        a: String,
        b: String,
        itineraries: List<Itinerary>,
        alertStopsBefore: Int,
        alertBeforeTransfer: Boolean,
        existing: Trip?,
    ): Trip = Trip(
        id = existing?.id ?: UUID.randomUUID().toString(),
        name = name.trim().ifEmpty { "${stopName(a)} ⇄ ${stopName(b)}" },
        networkId = networkId,
        stopA = a,
        stopB = b,
        lineId = null,
        alertStopsBefore = alertStopsBefore,
        active = existing?.active ?: true,
        createdAt = existing?.createdAt ?: (System.currentTimeMillis() / 1000.0),
        variants = itineraries.map { it.toVariant() },
        alertBeforeTransfer = alertBeforeTransfer,
    )

    fun setOneShot(stopId: String?) = save(
        data.withOneShot(
            stopId?.let { OneShotAlert(networkId, it, data.settings.defaultAlertStopsBefore, System.currentTimeMillis() / 1000.0) },
        ),
    )

    fun updateSettings(defaultAlertStopsBefore: Int = data.settings.defaultAlertStopsBefore, vibrate: Boolean = data.settings.vibrate) =
        save(data.withSettings(data.settings.copy(networkId = data.settings.networkId ?: network?.id, defaultAlertStopsBefore = defaultAlertStopsBefore, vibrate = vibrate)))

    fun stop(id: String): Stop? = index?.stop(id)
    fun stopName(id: String): String = stop(id)?.name ?: context.getString(R.string.terminus_stop_unknown)
    fun search(query: String): List<Stop> = index?.searchStops(query, 40).orEmpty()
    fun linesAt(stopId: String): List<Line> = index?.linesAt(stopId).orEmpty()

    /** Itineraries from `from` to `to`: bus-free first, then fewest transfers. */
    fun itineraries(from: String, to: String): List<Itinerary> = index?.itineraries(from, to, 3, 8).orEmpty()

    /** Saved variants of a trip, in the A to B direction. */
    fun routes(trip: Trip): List<Itinerary> = index?.itinerariesOf(trip).orEmpty()

    fun route(trip: Trip): Itinerary? = routes(trip).firstOrNull()
}
