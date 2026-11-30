package dev.chevrier.terminus.shared

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingReaderTest {
    private val fixture = File(javaClass.getResource("/sample-export.zip")!!.toURI())

    @Test
    fun readsSyntheticExport() {
        val r = RecordingReader.read(fixture)
        assertEquals(120, r.locations.size)
        assertEquals(7200, r.motion.size)
        assertEquals(3, r.activity.size)
        assertEquals(360, r.altitude.size)
        assertEquals(listOf(MarkerKind.MONTE, MarkerKind.A_QUAI, MarkerKind.REPART, MarkerKind.MONTE, MarkerKind.DESCENDU),
            r.markers.map { it.kind })
        assertEquals(7, r.battery.size)
        assertEquals("D vers Gare de Vénissieux", r.meta?.note)
        assertEquals(3, r.meta?.schemaVersion)
        assertEquals(listOf("metro", null, null, "tram", null), r.markers.map { it.mode })
        assertEquals(TransportMode.METRO, r.meta?.transportMode)
    }

    @Test
    fun writeThenReadFolderRoundTrip() {
        val dir = Files.createTempDirectory("rec").toFile()
        val locs = listOf(
            LocationSample(100.0, 45.1234567, 4.7654321, 5.0, 170.0, 3.0, 1.25, 0.5, 90.0, 10.0, false),
            LocationSample(101.0, 45.1234568, 4.7654322, -1.0, 170.0, -1.0, -1.0, -1.0, -1.0, -1.0, true),
        )
        val marks = listOf(Marker(100.5, MarkerKind.MONTE, null, null, null), Marker(101.0, MarkerKind.DESCENDU, 45.1, 4.7, 5.0))
        File(dir, LocationSample.FILE_NAME).writeText((listOf(LocationSample.csvHeader) + locs.map { it.toCsvRow() }).joinToString("\n") + "\n")
        File(dir, Marker.FILE_NAME).writeText((listOf(Marker.csvHeader) + marks.map { it.toCsvRow() }).joinToString("\n") + "\n")
        val meta = SessionMeta.of(DeviceInfo("iPhone", "iOS 26.1"), 100.0, 101.0, 2, 2, TransportMode.BUS, "test")
        File(dir, SessionMeta.FILE_NAME).writeText(meta.toJson())

        val r = RecordingReader.read(dir)
        assertEquals(locs, r.locations)
        assertEquals(marks, r.markers)
        assertEquals(meta, r.meta)
        assertEquals(emptyList(), r.motion)
    }

    @Test
    fun zipEntriesAreInsideARootFolder() {
        ZipFile(fixture).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            assertEquals(true, names.all { it.startsWith("2026-11-28_08-15-00_d-vers-gare-de-venissieux/") })
        }
    }
}
