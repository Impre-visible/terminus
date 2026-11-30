package dev.chevrier.terminus.inspect

import dev.chevrier.terminus.shared.RecordingReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReportTest {
    private val fixture = File("../../shared/src/jvmTest/resources/sample-export.zip")

    @Test
    fun analyzesFixture() {
        val a = Report.analyze(RecordingReader.read(fixture))
        assertEquals(360.0, a.durationS!!, 0.001)
        assertEquals(20.0, a.motionHz!!, 0.01)
        assertEquals(1, a.gpsGaps.size)
        assertEquals(241.0, a.gpsGaps.single().duration, 0.01)
        assertEquals(5, a.markers.size)
        assertEquals("Metro", a.mode)
        assertEquals(70.0, a.markers.first().first, 0.001)
        assertEquals("Boarded (Metro)", a.markers.first().second)
        assertEquals("Boarded (Tram)", a.markers[3].second)
        assertEquals(80.0, a.batteryStart)
        assertEquals(78.0, a.batteryEnd)
        val text = Report.render(a)
        assertTrue(text.contains("used 2 %"), text)
    }

    @Test
    fun clockFormat() {
        assertEquals("1:10.0", Report.clock(70.0))
        assertEquals("0:05.5", Report.clock(5.5))
        assertEquals("-0:11.5", Report.clock(-11.5))
    }
}
