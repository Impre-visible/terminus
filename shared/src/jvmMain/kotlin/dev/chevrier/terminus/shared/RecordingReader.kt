package dev.chevrier.terminus.shared

import java.io.File
import java.util.zip.ZipFile

/** A recording read back as typed objects. Missing files give empty lists. */
data class Recording(
    val name: String,
    val meta: SessionMeta?,
    val locations: List<LocationSample>,
    val motion: List<MotionSample>,
    val activity: List<ActivitySample>,
    val altitude: List<AltitudeSample>,
    val markers: List<Marker>,
    val battery: List<BatterySample>,
)

/**
 * Reads back an exported recording: a zip (as produced by the Export button,
 * with or without a root folder) or a folder.
 */
object RecordingReader {
    fun read(path: File): Recording {
        require(path.exists()) { "Not found: $path" }
        val files: Map<String, String> = when {
            path.isDirectory -> readFolder(path)
            path.name.endsWith(".zip", ignoreCase = true) -> readZip(path)
            else -> throw IllegalArgumentException("Neither a folder nor a .zip: $path")
        }
        return parse(path.name.removeSuffix(".zip"), files)
    }

    /** Parses a recording from the text content of each file, keyed by name. */
    fun parse(name: String, files: Map<String, String>): Recording {
        fun <T> table(file: String, header: List<String>, parse: (List<String>) -> T, legacy: List<String>? = null): List<T> {
            val text = files[file] ?: return emptyList()
            val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
            if (lines.isEmpty()) return emptyList()
            val found = splitCsvLine(lines.first())
            require(found == header || found == legacy) { "$file: unexpected header $found, expected $header" }
            return lines.drop(1).mapIndexed { i, line ->
                try {
                    parse(splitCsvLine(line))
                } catch (e: Exception) {
                    throw IllegalArgumentException("$file line ${i + 2}: ${e.message}", e)
                }
            }
        }
        return Recording(
            name = name,
            meta = files[SessionMeta.FILE_NAME]?.let { SessionMeta.fromJson(it) },
            locations = table(LocationSample.FILE_NAME, LocationSample.HEADER, LocationSample::fromCsv),
            motion = table(MotionSample.FILE_NAME, MotionSample.HEADER, MotionSample::fromCsv),
            activity = table(ActivitySample.FILE_NAME, ActivitySample.HEADER, ActivitySample::fromCsv),
            altitude = table(AltitudeSample.FILE_NAME, AltitudeSample.HEADER, AltitudeSample::fromCsv),
            markers = table(Marker.FILE_NAME, Marker.HEADER, Marker::fromCsv, Marker.LEGACY_HEADER),
            battery = table(BatterySample.FILE_NAME, BatterySample.HEADER, BatterySample::fromCsv),
        )
    }

    private val KNOWN = setOf(
        LocationSample.FILE_NAME, MotionSample.FILE_NAME, ActivitySample.FILE_NAME,
        AltitudeSample.FILE_NAME, Marker.FILE_NAME, BatterySample.FILE_NAME, SessionMeta.FILE_NAME,
    )

    private fun readFolder(dir: File): Map<String, String> {
        val direct = dir.listFiles().orEmpty().filter { it.isFile && it.name in KNOWN }
        val source = if (direct.isNotEmpty()) {
            direct
        } else {
            // Parent folder holding a single recording subfolder.
            val sub = dir.listFiles().orEmpty().filter { it.isDirectory }
            require(sub.size == 1) { "No recording files in $dir" }
            sub.single().listFiles().orEmpty().filter { it.isFile && it.name in KNOWN }
        }
        return source.associate { it.name to it.readText() }
    }

    private fun readZip(file: File): Map<String, String> = ZipFile(file).use { zip ->
        zip.entries().asSequence()
            .filter { !it.isDirectory && !it.name.startsWith("__MACOSX") }
            .filter { it.name.substringAfterLast('/') in KNOWN }
            .associate { entry ->
                entry.name.substringAfterLast('/') to zip.getInputStream(entry).readBytes().decodeToString()
            }
    }
}
