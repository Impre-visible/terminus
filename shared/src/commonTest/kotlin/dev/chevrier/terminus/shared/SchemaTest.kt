package dev.chevrier.terminus.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SchemaTest {
    @Test
    fun headersMatchPrototype() {
        assertEquals("t,lat,lon,h_acc,alt,v_acc,speed,speed_acc,course,course_acc,stationary", LocationSample.csvHeader)
        assertEquals("t,ax,ay,az,gx,gy,gz,mx,my,mz,mag_acc", MotionSample.csvHeader)
        assertEquals("t,stationary,walking,running,automotive,cycling,unknown,confidence", ActivitySample.csvHeader)
        assertEquals("t,rel_alt_m,pressure_kpa", AltitudeSample.csvHeader)
        assertEquals("t,kind,lat,lon,h_acc,mode", Marker.csvHeader)
        assertEquals("t,level_pct,state,low_power", BatterySample.csvHeader)
    }

    @Test
    fun locationRow() {
        val s = LocationSample(1732780800.1234, 45.7578137, 4.8320114, 4.7, 172.33, 3.0, 11.2, 0.5, 182.0, 12.3, false)
        assertEquals("1732780800.123,45.7578137,4.8320114,4.7,172.3,3.0,11.20,0.50,182.0,12.3,0", s.toCsvRow())
    }

    @Test
    fun invalidSpeedAndAccuracyAreKept() {
        val s = LocationSample(1.0, 45.0, 4.0, -1.0, 0.0, -1.0, -1.0, -1.0, -1.0, -1.0, true)
        val row = s.toCsvRow()
        assertEquals("1.000,45.0000000,4.0000000,-1.0,0.0,-1.0,-1.00,-1.00,-1.0,-1.0,1", row)
        assertEquals(s, LocationSample.fromCsv(splitCsvLine(row)))
    }

    @Test
    fun motionRow() {
        val s = MotionSample(10.0, 0.01234, -0.5, 0.00005, 0.0, 0.0, -1.0, 12.345, -40.0, 3.999, -1)
        assertEquals("10.000,0.0123,-0.5000,0.0001,0.0000,0.0000,-1.0000,12.35,-40.00,4.00,-1", s.toCsvRow())
    }

    @Test
    fun activityRow() {
        val s = ActivitySample(5.5, false, false, false, true, false, false, 2)
        assertEquals("5.500,0,0,0,1,0,0,2", s.toCsvRow())
        assertEquals(s, ActivitySample.fromCsv(splitCsvLine(s.toCsvRow())))
    }

    @Test
    fun altitudeAndBatteryRows() {
        assertEquals("1.000,-12.35,98.7654", AltitudeSample(1.0, -12.345678, 98.76543).toCsvRow())
        assertEquals("1.000,85,1,0", BatterySample(1.0, 85.0, 1, false).toCsvRow())
        // Niveau inconnu : UIDevice renvoie -1, soit -100 %.
        assertEquals("1.000,-100,0,1", BatterySample(1.0, -100.0, 0, true).toCsvRow())
    }

    @Test
    fun markerWithAndWithoutLocation() {
        val with = Marker(2.0, MarkerKind.A_QUAI, 45.1, 4.2, 8.0)
        assertEquals("2.000,a_quai,45.1000000,4.2000000,8.0,", with.toCsvRow())
        val without = Marker(3.0, MarkerKind.MONTE, null, null, null, "tram")
        assertEquals("3.000,monte,,,,tram", without.toCsvRow())
        assertEquals(TransportMode.TRAM, without.transportMode)
        assertEquals(without, Marker.fromCsv(splitCsvLine(without.toCsvRow())))
        assertEquals(listOf("monte", "a_quai", "repart", "descendu"), MarkerKind.entries.map { it.code })
    }

    @Test
    fun roundTripKeepsValuesAtFormatPrecision() {
        val s = LocationSample(1732780800.123, 45.7578137, 4.8320114, 4.7, 172.3, 3.0, 11.2, 0.5, 182.0, 12.3, true)
        assertEquals(s, LocationSample.fromCsv(splitCsvLine(s.toCsvRow())))
        val m = MotionSample(1.25, 0.0123, -0.5, 0.0, 0.1, 0.2, -0.98, 12.35, -40.0, 4.0, 2)
        assertEquals(m, MotionSample.fromCsv(splitCsvLine(m.toCsvRow())))
        val b = BatterySample(9.0, 42.0, 2, true)
        assertEquals(b, BatterySample.fromCsv(splitCsvLine(b.toCsvRow())))
        val a = AltitudeSample(9.0, -3.21, 101.325)
        assertEquals(a, AltitudeSample.fromCsv(splitCsvLine(a.toCsvRow())))
    }

    @Test
    fun badRowsAreRejected() {
        assertFailsWith<IllegalArgumentException> { LocationSample.fromCsv(listOf("1", "2")) }
        assertFailsWith<IllegalArgumentException> { Marker.fromCsv(splitCsvLine("1.000,inconnu,,,")) }
        // Fichiers des schémas 1 et 2 : 5 colonnes, sans mode.
        assertEquals(Marker(1.0, MarkerKind.REPART, null, null, null), Marker.fromCsv(splitCsvLine("1.000,repart,,,")))
        assertTrue(splitCsvLine("1,2\r") == listOf("1", "2"))
    }
}
