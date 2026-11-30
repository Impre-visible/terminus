package dev.chevrier.terminus.recorder

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dev.chevrier.terminus.shared.AltitudeSample
import dev.chevrier.terminus.shared.BatterySample
import dev.chevrier.terminus.shared.DeviceInfo
import dev.chevrier.terminus.shared.LocationSample
import dev.chevrier.terminus.shared.MotionSample

/**
 * Foreground service (location type): GPS 1 Hz, motion 20 Hz, barometer, battery.
 * Accelerations are converted to g and sensor timestamps to Unix seconds,
 * to stay comparable with iPhone recordings.
 */
class RecordingService : Service() {
    private lateinit var sensors: SensorManager
    private lateinit var locationManager: LocationManager
    private lateinit var sensorThread: HandlerThread
    private val main = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var session: RecordingSession? = null

    // Offset between the phone's boot clock and Unix time.
    private val bootOffset = System.currentTimeMillis() / 1000.0 - SystemClock.elapsedRealtimeNanos() / 1e9

    private val gravity = DoubleArray(3)
    private val magnetic = DoubleArray(3)
    private var magAccuracy = -1
    private var pressureStartAlt: Double? = null
    private var lastAltitudeT = 0.0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (session != null) return START_STICKY
        startInForeground()
        val s = RecordingSession(
            RecorderState.root(this),
            RecorderState.note,
            RecorderState.mode,
            DeviceInfo(Build.MODEL, "Android ${Build.VERSION.RELEASE}"),
        )
        session = s
        RecorderState.session = s
        RecorderState.isRecording = true
        RecorderState.startMillis = System.currentTimeMillis()
        RecorderState.locationCount = 0
        RecorderState.markerCount = 0
        RecorderState.accuracy = null
        RecorderState.speedKmh = null

        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "terminus:recorder").apply { acquire(4 * 60 * 60 * 1000L) }

        // Location first: it is what justifies the foreground service.
        startLocation()
        startSensors()
        main.post(batteryTick)
        RecorderState.refresh(this)
        return START_STICKY
    }

    override fun onDestroy() {
        locationManager.removeUpdates(locationListener)
        sensors.unregisterListener(sensorListener)
        main.removeCallbacksAndMessages(null)
        session?.let {
            logBattery()
            it.finish(RecorderState.markerCount, RecorderState.locationCount)
        }
        sensorThread.quitSafely()
        wakeLock?.takeIf { it.isHeld }?.release()
        session = null
        RecorderState.session = null
        RecorderState.isRecording = false
        RecorderState.refresh(this)
        super.onDestroy()
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.recorder_notification_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle(getString(R.string.recorder_notification_title))
            .setContentText(RecorderState.note.ifBlank { getString(R.string.recorder_notification_default_text) })
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
    }

    @SuppressLint("MissingPermission")
    private fun startLocation() {
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locationListener, Looper.getMainLooper())
        } catch (e: Exception) {
            RecorderState.error = getString(R.string.recorder_error_gps, e.message.orEmpty())
        }
    }

    private val locationListener = LocationListener { loc: Location ->
        val s = session ?: return@LocationListener
        RecorderState.locationCount++
        RecorderState.accuracy = if (loc.hasAccuracy()) loc.accuracy else null
        RecorderState.speedKmh = if (loc.hasSpeed()) loc.speed * 3.6f else null
        RecorderState.lastLat = loc.latitude
        RecorderState.lastLon = loc.longitude
        s.locations.write(
            LocationSample(
                t = loc.time / 1000.0,
                lat = loc.latitude,
                lon = loc.longitude,
                hAcc = if (loc.hasAccuracy()) loc.accuracy.toDouble() else -1.0,
                alt = if (loc.hasAltitude()) loc.altitude else 0.0,
                vAcc = if (loc.hasVerticalAccuracy()) loc.verticalAccuracyMeters.toDouble() else -1.0,
                speed = if (loc.hasSpeed()) loc.speed.toDouble() else -1.0,
                speedAcc = if (loc.hasSpeedAccuracy()) loc.speedAccuracyMetersPerSecond.toDouble() else -1.0,
                course = if (loc.hasBearing()) loc.bearing.toDouble() else -1.0,
                courseAcc = if (loc.hasBearingAccuracy()) loc.bearingAccuracyDegrees.toDouble() else -1.0,
                // No Android equivalent of CLLocationUpdate.isStationary.
                stationary = false,
            ).toCsvRow(),
        )
    }

    private fun startSensors() {
        sensors = getSystemService(SENSOR_SERVICE) as SensorManager
        sensorThread = HandlerThread("sensors").apply { start() }
        val handler = Handler(sensorThread.looper)
        val period = 50_000 // µs, i.e. 20 Hz
        listOf(Sensor.TYPE_GRAVITY, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_LINEAR_ACCELERATION).forEach { type ->
            sensors.getDefaultSensor(type)?.let { sensors.registerListener(sensorListener, it, period, handler) }
        }
        sensors.getDefaultSensor(Sensor.TYPE_PRESSURE)?.let {
            sensors.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL, handler)
        }
    }

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val s = session ?: return
            val t = e.timestamp / 1e9 + bootOffset
            when (e.sensor.type) {
                Sensor.TYPE_GRAVITY -> for (i in 0..2) gravity[i] = e.values[i] / G
                Sensor.TYPE_MAGNETIC_FIELD -> for (i in 0..2) magnetic[i] = e.values[i].toDouble()
                // One row per acceleration sample, with the last known gravity and magnetic field.
                Sensor.TYPE_LINEAR_ACCELERATION -> s.motion.write(
                    MotionSample(
                        t, e.values[0] / G, e.values[1] / G, e.values[2] / G,
                        gravity[0], gravity[1], gravity[2],
                        magnetic[0], magnetic[1], magnetic[2],
                        magAccuracy,
                    ).toCsvRow(),
                )
                Sensor.TYPE_PRESSURE -> {
                    if (t - lastAltitudeT < 1.0) return
                    lastAltitudeT = t
                    val hPa = e.values[0]
                    val alt = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, hPa).toDouble()
                    val start = pressureStartAlt ?: alt.also { pressureStartAlt = it }
                    s.altitude.write(AltitudeSample(t, alt - start, hPa / 10.0).toCsvRow())
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
            // SENSOR_STATUS 0..3 mapped to the iOS scale -1..2.
            if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) magAccuracy = accuracy - 1
        }
    }

    // Battery every 60 s, plus one reading on stop.
    private val batteryTick = object : Runnable {
        override fun run() {
            logBattery()
            main.postDelayed(this, 60_000)
        }
    }

    private fun logBattery() {
        val s = session ?: return
        val now = System.currentTimeMillis()
        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val status = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        val state = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> 2
            BatteryManager.BATTERY_STATUS_FULL -> 3
            BatteryManager.BATTERY_STATUS_DISCHARGING, BatteryManager.BATTERY_STATUS_NOT_CHARGING -> 1
            else -> 0
        }
        val lowPower = (getSystemService(POWER_SERVICE) as PowerManager).isPowerSaveMode
        s.battery.write(BatterySample(now / 1000.0, if (level in 0..100) level.toDouble() else -100.0, state, lowPower).toCsvRow())
    }

    companion object {
        private const val CHANNEL = "recording"
        private const val G = 9.80665
    }
}
