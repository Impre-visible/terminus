package dev.chevrier.terminus.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import dev.chevrier.terminus.R
import dev.chevrier.terminus.shared.network.Itinerary
import dev.chevrier.terminus.shared.network.Leg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One step = one stop of a leg. The last stop of a leg is a transfer. */
data class LiveStep(val stopId: String, val leg: Int, val isLegEnd: Boolean)

fun stepsOf(it: Itinerary): List<LiveStep> = buildList {
    it.legs.forEachIndexed { i, leg ->
        leg.stopIds.forEachIndexed { k, id ->
            // The boarding stop of a following leg is already counted as the end of the previous one.
            if (i > 0 && k == 0 && id == it.legs[i - 1].toStop) return@forEachIndexed
            add(LiveStep(id, i, k == leg.stopIds.lastIndex))
        }
    }
}

fun modeIcon(mode: String): Int = when (mode) {
    "metro" -> R.drawable.ic_mode_metro
    "tram" -> R.drawable.ic_mode_tram
    "train" -> R.drawable.ic_mode_train
    "ferry" -> R.drawable.ic_mode_ferry
    "cable" -> R.drawable.ic_mode_cable
    else -> R.drawable.ic_mode_bus
}

/**
 * Trip simulation shared by the screen and [LiveTripService]. The service keeps it running with
 * the screen off and shows it as a Live Update (Android 16+, promoted ongoing notification with a
 * status bar chip), or as an ongoing notification on older versions.
 */
object LiveTrip {
    const val STEP_MILLIS = 5_000L

    var tripId by mutableStateOf<String?>(null)
        private set
    var variant by mutableIntStateOf(0)
        private set
    var itinerary by mutableStateOf<Itinerary?>(null)
        private set
    var steps by mutableStateOf<List<LiveStep>>(emptyList())
        private set
    var current by mutableIntStateOf(0)
        internal set
    var running by mutableStateOf(false)
        internal set
    /** Incremented at each alert, to trigger haptics on screen. */
    var alertTick by mutableIntStateOf(0)
        internal set
    var alertStopsBefore by mutableIntStateOf(1)
        private set

    /** Step at which an alert fires -> step it announces (a transfer or the destination). */
    internal var alertTargets: Map<Int, Int> = emptyMap()

    fun isRunning(tripId: String, variant: Int) = running && this.tripId == tripId && this.variant == variant

    fun start(context: Context, tripId: String, variant: Int) {
        val store = AppStore.get(context)
        val trip = store.trips.firstOrNull { it.id == tripId } ?: return
        val itinerary = store.routes(trip).getOrNull(variant) ?: return
        this.tripId = tripId
        this.variant = variant
        this.itinerary = itinerary
        steps = stepsOf(itinerary)
        current = 0
        alertStopsBefore = maxOf(1, trip.alertStopsBefore)
        val targets = steps.indices.filter { steps[it].isLegEnd && steps[it].leg < itinerary.legs.lastIndex } + steps.lastIndex
        alertTargets = targets.associateBy { maxOf(1, it - alertStopsBefore) }
        running = true
        ContextCompat.startForegroundService(context, Intent(context, LiveTripService::class.java))
    }

    fun stop(context: Context) {
        running = false
        context.stopService(Intent(context, LiveTripService::class.java))
    }

    val arrived: Boolean get() = steps.isNotEmpty() && current >= steps.lastIndex

    /**
     * Stop to get off at for the current leg: the next transfer or the destination. On a transfer
     * stop it already points at the end of the next leg.
     */
    val targetIndex: Int get() =
        if (arrived) maxOf(0, steps.lastIndex)
        else steps.indices.firstOrNull { it > current && steps[it].isLegEnd } ?: steps.lastIndex

    /** Stops left before getting off the current vehicle (not before the destination). */
    val stopsLeft: Int get() = if (arrived) 0 else targetIndex - current

    /** The leg being ridden, or the one about to be boarded on a transfer stop. */
    val currentLeg: Leg? get() = itinerary?.takeIf { steps.isNotEmpty() }?.let { it.legs[steps[targetIndex].leg] }

    /** Transfer ending the current leg, if any: (step index, step). */
    fun nextTransfer(): IndexedValue<LiveStep>? {
        val it = itinerary ?: return null
        if (arrived) return null
        val step = steps[targetIndex]
        return if (step.leg < it.legs.lastIndex) IndexedValue(targetIndex, step) else null
    }

    val getOffNext: Boolean get() = stopsLeft == 1

    fun status(context: Context): String {
        val it = itinerary ?: return ""
        val store = AppStore.get(context)
        val destination = store.stopName(steps.last().stopId)
        val transfer = nextTransfer()
        return when {
            arrived -> context.getString(R.string.terminus_live_arrived)
            transfer == null && stopsLeft <= alertStopsBefore -> context.getString(R.string.terminus_live_get_off_next)
            transfer != null -> {
                val nextLine = it.legs[transfer.value.leg + 1].line.shortName
                if (stopsLeft == 1) context.getString(R.string.terminus_live_next_transfer, nextLine)
                else context.getString(R.string.terminus_live_transfer_at, store.stopName(transfer.value.stopId), nextLine)
            }
            else -> context.resources.getQuantityString(R.plurals.terminus_live_will_alert, alertStopsBefore, alertStopsBefore, destination)
        }
    }
}

/** Foreground service that advances the simulation and keeps the Live Update up to date. */
class LiveTripService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        job?.cancel()
        job = scope.launch { run() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        LiveTrip.running = false
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    private suspend fun run() {
        val store = AppStore.get(this)
        val itinerary = LiveTrip.itinerary ?: return stopSelf()
        val steps = LiveTrip.steps
        while (LiveTrip.current < steps.lastIndex && LiveTrip.running) {
            delay(LiveTrip.STEP_MILLIS)
            if (!LiveTrip.running) break
            LiveTrip.current++
            val current = LiveTrip.current
            val target = LiveTrip.alertTargets[current]
            if (target != null) {
                LiveTrip.alertTick++
                val step = steps[target]
                if (target < steps.lastIndex) {
                    Notifier.transferAlert(this, store.stopName(step.stopId), itinerary.legs[step.leg + 1].line.shortName)
                } else {
                    Notifier.stopAlert(this, store.stopName(steps.last().stopId), itinerary.legs.last().line.shortName)
                }
            }
            notifyLive()
        }
        LiveTrip.running = false
        notifyLive()
        delay(60_000)
        stopSelf()
    }

    private fun notifyLive() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL, getString(R.string.terminus_live_channel_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = getString(R.string.terminus_live_channel_description)
            setSound(null, null)
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val itinerary = LiveTrip.itinerary
        val leg = LiveTrip.currentLeg
        val stopsLeft = LiveTrip.stopsLeft
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (LiveTrip.arrived) getString(R.string.terminus_live_arrived)
        else resources.getQuantityString(R.plurals.terminus_live_stops_left, stopsLeft, stopsLeft)
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(modeIcon(leg?.line?.mode ?: "bus"))
            .setContentTitle(title)
            .setContentText(LiveTrip.status(this))
            .setContentIntent(open)
            .setOngoing(LiveTrip.running)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            // Live Update (Android 16+): promoted to the lock screen top and a status bar chip
            // showing the number of stops left.
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(stopsLeft.toString())
        if (itinerary != null && leg != null) {
            // One progress segment per leg, in the line's color; the tracker shows the vehicle.
            val style = NotificationCompat.ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(LiveTrip.current)
                .setProgressTrackerIcon(IconCompat.createWithResource(this, modeIcon(leg.line.mode)))
            itinerary.legs.forEachIndexed { i, l ->
                val length = LiveTrip.steps.count { it.leg == i }.coerceAtLeast(1)
                style.addProgressSegment(NotificationCompat.ProgressStyle.Segment(length).setColor(hexColorInt(l.line.color)))
            }
            builder.setStyle(style)
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL = "live_trip"
        private const val NOTIFICATION_ID = 10
    }
}

private fun hexColorInt(hex: String): Int =
    runCatching { (0xFF000000 or hex.trim('#').toLong(16)).toInt() }.getOrDefault(0xFF8E8E93.toInt())
