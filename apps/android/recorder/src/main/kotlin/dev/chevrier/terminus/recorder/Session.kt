package dev.chevrier.terminus.recorder

import dev.chevrier.terminus.shared.ActivitySample
import dev.chevrier.terminus.shared.AltitudeSample
import dev.chevrier.terminus.shared.BatterySample
import dev.chevrier.terminus.shared.DeviceInfo
import dev.chevrier.terminus.shared.LocationSample
import dev.chevrier.terminus.shared.Marker
import dev.chevrier.terminus.shared.MotionSample
import dev.chevrier.terminus.shared.SessionMeta
import dev.chevrier.terminus.shared.SessionNaming
import dev.chevrier.terminus.shared.TransportMode
import java.io.BufferedWriter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Écrit des lignes CSV sur une file dédiée, tampon vidé toutes les 5 s ou tous les 16 Ko. */
class CsvWriter(file: File, header: String) {
    private val executor = Executors.newSingleThreadExecutor()
    private val out: BufferedWriter = file.bufferedWriter(bufferSize = 16_384)
    private var lastFlush = System.currentTimeMillis()
    @Volatile private var closed = false

    init { write(header) }

    fun write(line: String) {
        if (closed) return
        executor.execute {
            if (closed) return@execute
            out.write(line); out.write("\n")
            val now = System.currentTimeMillis()
            if (now - lastFlush > 5_000) { out.flush(); lastFlush = now }
        }
    }

    fun close() {
        executor.execute { out.flush(); out.close() }
        closed = true
        executor.shutdown()
        executor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)
    }
}

/** Un enregistrement = un dossier avec un CSV par capteur et un meta.json (même format que sur iPhone). */
class RecordingSession(root: File, val note: String, val mode: TransportMode, private val device: DeviceInfo) {
    val start: Double = System.currentTimeMillis() / 1000.0
    val folder: File

    init {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())
        folder = File(root, SessionNaming.folderName(stamp, note)).apply { mkdirs() }
    }

    val locations = CsvWriter(File(folder, LocationSample.FILE_NAME), LocationSample.csvHeader)
    val motion = CsvWriter(File(folder, MotionSample.FILE_NAME), MotionSample.csvHeader)
    // Pas d'équivalent de CMMotionActivity sans les services Google : fichier vide (en-tête seul).
    val activity = CsvWriter(File(folder, ActivitySample.FILE_NAME), ActivitySample.csvHeader)
    val altitude = CsvWriter(File(folder, AltitudeSample.FILE_NAME), AltitudeSample.csvHeader)
    val markers = CsvWriter(File(folder, Marker.FILE_NAME), Marker.csvHeader)
    val battery = CsvWriter(File(folder, BatterySample.FILE_NAME), BatterySample.csvHeader)

    init { writeMeta(null, 0, 0) }

    fun finish(markerCount: Int, locationCount: Int) {
        listOf(locations, motion, activity, altitude, markers, battery).forEach { it.close() }
        writeMeta(System.currentTimeMillis() / 1000.0, markerCount, locationCount)
    }

    private fun writeMeta(end: Double?, markerCount: Int, locationCount: Int) {
        File(folder, SessionMeta.FILE_NAME).writeText(SessionMeta.of(device, start, end, locationCount, markerCount, mode, note).toJson())
    }
}
