package dev.chevrier.terminus.shared

import dev.chevrier.terminus.shared.network.Direction
import dev.chevrier.terminus.shared.network.Line
import dev.chevrier.terminus.shared.network.Network
import dev.chevrier.terminus.shared.network.NetworkIndex
import dev.chevrier.terminus.shared.network.Source
import dev.chevrier.terminus.shared.network.Stop
import dev.chevrier.terminus.shared.trips.AppData
import dev.chevrier.terminus.shared.trips.DonationPolicy
import dev.chevrier.terminus.shared.trips.OneShotAlert
import dev.chevrier.terminus.shared.trips.Trip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NetworkTest {
    private val stops = listOf(
        Stop("1", "Garibaldi", 45.75, 4.85),
        Stop("2", "Grange Blanche", 45.74, 4.88),
        Stop("3", "Gare de Vénissieux", 45.70, 4.88),
        Stop("4", "Gare Part-Dieu Vivier Merle", 45.76, 4.86),
    )
    private val d = Line("D", "D", "Vaise - Vénissieux", "metro", "009E3D", "FFFFFF", listOf(
        Direction("Gare de Vénissieux", listOf("1", "2", "3")),
        Direction("Gare de Vaise", listOf("3", "2", "1")),
    ))
    private val bus = Line("C9", "C9", "Bus", "bus", "4B5563", "FFFFFF", listOf(Direction("Vénissieux", listOf("4", "1", "3"))))
    private val network = Network("fr-test", "Test", "Lyon", "FR", Source("u", "ODbL-1.0", "a"), "2026-11-28T00:00:00Z", stops, listOf(bus, d))
    private val index = NetworkIndex(network)

    @Test
    fun searchIgnoresAccentsAndPrefersPrefix() {
        assertEquals(listOf("Gare de Vénissieux"), index.searchStops("venissieux").map { it.name })
        assertEquals(listOf("Gare de Vénissieux", "Gare Part-Dieu Vivier Merle"), index.searchStops("gare").map { it.name })
        assertEquals(listOf("Gare Part-Dieu Vivier Merle"), index.searchStops("part dieu").map { it.name })
        assertTrue(index.searchStops("  ").isEmpty())
    }

    @Test
    fun linesBetweenPutsMetroFirstAndRespectsDirection() {
        val options = index.linesBetween("1", "3")
        assertEquals(listOf("D", "C9"), options.map { it.line.shortName })
        assertEquals(2, options.first().stopCount)
        assertEquals(listOf("1", "2", "3"), options.first().stopIds)
        assertEquals(listOf("D"), index.linesBetween("3", "1").map { it.line.shortName })
        assertTrue(index.linesBetween("1", "1").isEmpty())
    }

    @Test
    fun linesAtStop() {
        assertEquals(listOf("D", "C9"), index.linesAt("1").map { it.shortName })
    }

    @Test
    fun networkJsonRoundTrip() {
        assertEquals(network, Network.fromJson(network.toJson()))
    }

    @Test
    fun appDataEditsAndPersists() {
        val t = Trip("t1", "Maison ⇄ Travail", "fr-test", "1", "3", lineId = "D", createdAt = 1.0)
        var data = AppData.empty().upsert(t)
        data = data.upsert(t.copy(name = "Travail"))
        assertEquals(listOf("Travail"), data.trips.map { it.name })
        data = data.withOneShot(OneShotAlert("fr-test", "2", createdAt = 2.0))
        val back = AppData.fromJsonOrEmpty(data.toJson())
        assertEquals(data, back)
        assertEquals(emptyList(), back.remove("t1").trips)
        assertNull(back.withOneShot(null).oneShot)
    }

    @Test
    fun corruptedFileGivesEmptyData() {
        assertEquals(AppData(), AppData.fromJsonOrEmpty("{pas du json"))
        assertEquals(AppData(), AppData.fromJsonOrEmpty(null))
    }

    @Test
    fun donationIsOfferedOnceAfterRealUse() {
        val trip = Trip("t", "x", "n", "1", "2", createdAt = 0.0)
        var data = AppData()
        repeat(10) { data = data.recordOpen() }
        assertEquals(false, DonationPolicy.shouldOffer(data))
        data = AppData().upsert(trip)
        repeat(4) { data = data.recordOpen() }
        assertEquals(false, DonationPolicy.shouldOffer(data))
        data = data.recordOpen()
        assertEquals(true, DonationPolicy.shouldOffer(data))
        data = data.markDonationOffered()
        assertEquals(false, DonationPolicy.shouldOffer(data.recordOpen()))
        assertEquals(data, AppData.fromJsonOrEmpty(data.toJson()))
    }

    @Test
    fun searchKey() {
        assertEquals("hotel de ville louis pradel", TextNormalizer.searchKey("Hôtel de Ville - Louis Pradel"))
    }
}
