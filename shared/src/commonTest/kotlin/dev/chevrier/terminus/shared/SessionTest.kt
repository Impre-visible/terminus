package dev.chevrier.terminus.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionTest {
    @Test
    fun transportModes() {
        assertEquals(listOf("metro", "tram", "bus", "train", "ferry", "cable"), TransportMode.entries.map { it.code })
        assertEquals(TransportMode.BUS, TransportMode.fromCode("bus"))
    }

    @Test
    fun slugRemovesAccentsAndPunctuation() {
        assertEquals("d-vers-gare-de-venissieux", SessionNaming.slug("D vers Gare de Vénissieux"))
        assertEquals("t4-hopital-feyzin-vienne", SessionNaming.slug("T4 Hôpital Feyzin Vienne"))
        assertEquals("ca-c-est-l-ete--", SessionNaming.slug("Ça c'est l'été !"))
        assertEquals("", SessionNaming.slug(""))
    }

    @Test
    fun slugIsTruncatedTo40() {
        val s = SessionNaming.slug("a".repeat(100))
        assertEquals(40, s.length)
    }

    @Test
    fun folderName() {
        assertEquals("2026-11-28_08-15-00_d-vers-gare-de-venissieux",
            SessionNaming.folderName("2026-11-28_08-15-00", "D vers Gare de Vénissieux"))
        assertEquals("2026-11-28_08-15-00", SessionNaming.folderName("2026-11-28_08-15-00", ""))
    }

    @Test
    fun metaJsonWhileRecordingHasNoEnd() {
        val meta = SessionMeta.of(DeviceInfo("iPhone", "iOS 26.1"), 1732780800.5, null, 0, 0, TransportMode.METRO, "D vers Gare de Vénissieux")
        val json = meta.toJson()
        assertFalse(json.contains("\"end\""))
        assertTrue(json.contains("\"schemaVersion\": 3"))
        assertTrue(json.contains("\"mode\": \"metro\""))
        assertTrue(json.contains("\"start\": 1732780800.500"))
        assertEquals(meta, SessionMeta.fromJson(json))
    }

    @Test
    fun metaJsonKeysAreSorted() {
        val meta = SessionMeta.of(DeviceInfo("iPhone", "iOS 26.1"), 1732780800.0, 1732781400.25, 120, 6, TransportMode.TRAM, "x")
        val json = meta.toJson()
        val keys = listOf("\"device\"", "\"end\"", "\"locations\"", "\"markers\"", "\"mode\"", "\"note\"", "\"schemaVersion\"", "\"start\"")
        val positions = keys.map { json.indexOf(it) }
        assertTrue(positions.all { it >= 0 } && positions == positions.sorted(), json)
        assertEquals(meta, SessionMeta.fromJson(json))
    }

    @Test
    fun metaFromPrototypeWithoutSchemaVersion() {
        // Fichier écrit par le prototype (JSONSerialization) : pas de schemaVersion, start en double complet.
        val text = """{"device":{"model":"iPhone","system":"iOS 18.1"},"locations":3,"markers":1,"note":"D","start":1732780800.123456}"""
        val meta = SessionMeta.fromJson(text)
        assertEquals(1, meta.schemaVersion)
        assertEquals(null, meta.transportMode)
        assertEquals(1732780800.123456, meta.start)
    }
}
