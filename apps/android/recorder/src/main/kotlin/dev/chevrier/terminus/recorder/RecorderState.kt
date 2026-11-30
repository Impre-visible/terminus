package dev.chevrier.terminus.recorder

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import dev.chevrier.terminus.shared.Marker
import dev.chevrier.terminus.shared.MarkerKind
import dev.chevrier.terminus.shared.TransportMode
import java.io.File

/** État partagé entre l'interface et le service d'enregistrement (lu et écrit sur le thread principal). */
object RecorderState {
    var note by mutableStateOf("")
    var mode by mutableStateOf(TransportMode.METRO)
    var isRecording by mutableStateOf(false)
        internal set
    var startMillis by mutableStateOf(0L)
        internal set
    var locationCount by mutableIntStateOf(0)
        internal set
    var markerCount by mutableIntStateOf(0)
        internal set
    var accuracy by mutableStateOf<Float?>(null)
        internal set
    var speedKmh by mutableStateOf<Float?>(null)
        internal set
    var sessions by mutableStateOf<List<File>>(emptyList())
        private set
    var error by mutableStateOf<String?>(null)

    internal var session: RecordingSession? = null
    internal var lastLat: Double? = null
    internal var lastLon: Double? = null

    fun root(context: Context): File = File(context.getExternalFilesDir(null) ?: context.filesDir, "recordings").apply { mkdirs() }

    fun refresh(context: Context) {
        sessions = root(context).listFiles { f -> f.isDirectory }.orEmpty().sortedByDescending { it.name }
    }

    fun start(context: Context) {
        error = null
        ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java))
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, RecordingService::class.java))
    }

    /** `boardingMode` : mode du véhicule pour un repère « Monté » (correspondances). */
    fun mark(kind: MarkerKind, boardingMode: TransportMode? = null) {
        val s = session ?: return
        markerCount++
        boardingMode?.let { mode = it }
        s.markers.write(Marker(System.currentTimeMillis() / 1000.0, kind, lastLat, lastLon, accuracy?.toDouble(), boardingMode?.code).toCsvRow())
    }

    fun delete(context: Context, folder: File) {
        if (folder == session?.folder) return
        folder.deleteRecursively()
        refresh(context)
    }
}
