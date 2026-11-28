package dev.chevrier.terminus.gtfs

import dev.chevrier.terminus.shared.network.Source
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class GtfsConverterTest {
    private fun gtfs(files: Map<String, String>): File {
        val f = Files.createTempFile("gtfs", ".zip").toFile()
        ZipOutputStream(f.outputStream()).use { z ->
            files.forEach { (name, content) ->
                z.putNextEntry(ZipEntry(name)); z.write(content.trimIndent().toByteArray()); z.closeEntry()
            }
        }
        return f
    }

    private val info = NetworkInfo("xx-test", "Test", "Ville", "FR", Source("https://example.org", "ODbL-1.0", "Test"))

    @Test
    fun convertsLinesDirectionsAndMergesPlatforms() {
        val zip = gtfs(
            mapOf(
                "routes.txt" to """
                    route_id,route_short_name,route_long_name,route_type,route_color,route_text_color
                    M,D,"Vaise - Vénissieux, ligne D",1,009E3D,FFFFFF
                    B,12,Bus 12,3,,
                """,
                "trips.txt" to """
                    route_id,service_id,trip_id,trip_headsign,direction_id
                    M,s,m1,Vénissieux,0
                    M,s,m2,Vénissieux,0
                    M,s,m3,Vaise,1
                    B,s,b1,,0
                """,
                "stop_times.txt" to """
                    trip_id,arrival_time,departure_time,stop_id,stop_sequence
                    m1,08:00:00,08:00:00,a0,1
                    m1,08:02:00,08:02:00,b0,2
                    m2,08:00:00,08:00:00,a0,1
                    m2,08:02:00,08:02:00,b0,2
                    m2,08:04:00,08:04:00,c0,3
                    m3,09:00:00,09:00:00,c1,1
                    m3,09:02:00,09:02:00,b1,2
                    m3,09:04:00,09:04:00,a1,3
                    b1,10:00:00,10:00:00,a0,1
                    b1,10:05:00,10:05:00,z,2
                """,
                "stops.txt" to """
                    stop_id,stop_name,stop_lat,stop_lon,parent_station
                    a0,Gare,45.0,4.0,
                    a1,Gare,45.0005,4.0005,
                    b0,"Centre, Place",45.01,4.0,
                    b1,"Centre, Place",45.0101,4.0,
                    c0,Terminus,45.02,4.0,P
                    c1,Terminus,45.02,4.0001,P
                    P,Terminus Station,45.02,4.00005,
                    z,Gare,45.5,4.5,
                """,
            ),
        )
        val n = GtfsConverter(zip).convert(info)
        assertEquals(listOf("12", "D"), n.lines.map { it.shortName })
        val d = n.lines.single { it.shortName == "D" }
        assertEquals("metro", d.mode)
        assertEquals(2, d.directions.size)
        val name = n.stops.associate { it.id to it.name }
        // Sens 0 : le voyage le plus long (m2) ; quais fusionnés entre les deux sens.
        assertEquals(listOf("Gare", "Centre, Place", "Terminus Station"), d.directions[0].stopIds.map { name.getValue(it) })
        assertEquals(d.directions[0].stopIds.reversed(), d.directions[1].stopIds)
        // « Gare » à 50 km n'est pas fusionnée avec l'autre « Gare ».
        val bus = n.lines.single { it.shortName == "12" }
        assertEquals(2, bus.directions[0].stopIds.toSet().size)
        assertEquals("4B5563", bus.color)
        assertEquals("Gare", bus.directions[0].headsign)
    }

    @Test
    fun modeMapping() {
        assertEquals("tram", GtfsConverter.modeOf(0))
        assertEquals("metro", GtfsConverter.modeOf(1))
        assertEquals("bus", GtfsConverter.modeOf(700))
        assertEquals("train", GtfsConverter.modeOf(109))
        assertEquals("cable", GtfsConverter.modeOf(7))
        assertEquals(null, GtfsConverter.modeOf(9999))
    }
}
