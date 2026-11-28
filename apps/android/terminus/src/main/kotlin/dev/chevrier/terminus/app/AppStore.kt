package dev.chevrier.terminus.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.chevrier.terminus.shared.network.Line
import dev.chevrier.terminus.shared.network.LineOption
import dev.chevrier.terminus.shared.network.Network
import dev.chevrier.terminus.shared.network.NetworkIndex
import dev.chevrier.terminus.shared.network.Stop
import dev.chevrier.terminus.shared.trips.AppData
import dev.chevrier.terminus.shared.trips.DonationPolicy
import dev.chevrier.terminus.shared.trips.OneShotAlert
import dev.chevrier.terminus.shared.trips.Trip
import java.io.File
import java.util.UUID

/**
 * État de l'appli : réseau embarqué (assets/fr-lyon-tcl.json) et données de l'utilisateur
 * stockées en local dans filesDir/terminus.json (format AppData partagé avec iOS).
 */
class AppStore(context: Context) {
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

    /** Vrai une seule fois, quand l'appli a déjà servi (règle partagée avec iOS). */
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

    fun update(trip: Trip, active: Boolean = trip.active, alertStopsBefore: Int = trip.alertStopsBefore) =
        upsert(trip.copy(active = active, alertStopsBefore = alertStopsBefore))

    fun newTrip(name: String, a: String, b: String, lineId: String?, alertStopsBefore: Int, existing: Trip?): Trip = Trip(
        id = existing?.id ?: UUID.randomUUID().toString(),
        name = name.trim().ifEmpty { "${stopName(a)} ⇄ ${stopName(b)}" },
        networkId = networkId,
        stopA = a,
        stopB = b,
        lineId = lineId,
        alertStopsBefore = alertStopsBefore,
        active = existing?.active ?: true,
        createdAt = existing?.createdAt ?: (System.currentTimeMillis() / 1000.0),
    )

    fun setOneShot(stopId: String?) = save(
        data.withOneShot(
            stopId?.let { OneShotAlert(networkId, it, data.settings.defaultAlertStopsBefore, System.currentTimeMillis() / 1000.0) },
        ),
    )

    fun updateSettings(defaultAlertStopsBefore: Int = data.settings.defaultAlertStopsBefore, vibrate: Boolean = data.settings.vibrate) =
        save(data.withSettings(data.settings.copy(networkId = data.settings.networkId ?: network?.id, defaultAlertStopsBefore = defaultAlertStopsBefore, vibrate = vibrate)))

    fun stop(id: String): Stop? = index?.stop(id)
    fun stopName(id: String): String = stop(id)?.name ?: "Arrêt inconnu"
    fun search(query: String): List<Stop> = index?.searchStops(query, 40).orEmpty()
    fun linesAt(stopId: String): List<Line> = index?.linesAt(stopId).orEmpty()

    fun options(from: String, to: String): List<LineOption> =
        index?.linesBetween(from, to).orEmpty().distinctBy { it.line.id }

    fun route(trip: Trip): LineOption? {
        val forward = options(trip.stopA, trip.stopB)
        val backward = options(trip.stopB, trip.stopA)
        return trip.lineId?.let { id -> forward.firstOrNull { it.line.id == id } ?: backward.firstOrNull { it.line.id == id } }
            ?: forward.firstOrNull() ?: backward.firstOrNull()
    }
}
