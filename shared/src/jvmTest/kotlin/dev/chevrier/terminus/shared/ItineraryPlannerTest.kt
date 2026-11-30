package dev.chevrier.terminus.shared

import dev.chevrier.terminus.shared.network.Network
import dev.chevrier.terminus.shared.network.NetworkIndex
import dev.chevrier.terminus.shared.trips.Trip
import dev.chevrier.terminus.shared.trips.itinerariesOf
import dev.chevrier.terminus.shared.trips.resolve
import dev.chevrier.terminus.shared.trips.toVariant
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tests sur le vrai réseau TCL de Lyon (data/networks/fr-lyon-tcl.json). */
class ItineraryPlannerTest {
    private val index = NetworkIndex(Network.fromJson(File("../data/networks/fr-lyon-tcl.json").readText()))

    /** Arrêt de ce nom desservi par la ligne donnée (plusieurs arrêts peuvent porter le même nom). */
    private fun stop(name: String, line: String) =
        index.searchStops(name).first { s -> s.name == name && index.linesAt(s.id).any { it.shortName == line } }.id

    private fun describe(it: dev.chevrier.terminus.shared.network.Itinerary) =
        it.legs.joinToString(" > ") { leg -> "${leg.line.shortName} ${index.stop(leg.fromStop)!!.name}-${index.stop(leg.toStop)!!.name}" }

    @Test
    fun directMetroComesFirst() {
        val plans = index.itineraries(stop("Garibaldi", "D"), stop("Gare de Vénissieux", "D"))
        assertEquals("D", plans.first().legs.single().line.shortName)
        assertEquals(0, plans.first().transfers)
    }

    @Test
    fun metroThenTramWithOneTransfer() {
        val plans = index.itineraries(stop("Parilly", "D"), stop("Croix-Luizet", "T1"))
        assertTrue(plans.isNotEmpty())
        val best = plans.first()
        println(plans.joinToString("\n") { describe(it) })
        assertEquals(1, best.transfers, describe(best))
        assertEquals("D", best.legs.first().line.shortName)
        assertTrue(best.legs.last().line.shortName in setOf("T1", "T4"), describe(best))
        // Plusieurs variantes : via Guillotière (T1) ou via Charpennes (T1/T4).
        val transferNames = plans.filter { it.transfers == 1 }.flatMap { p -> p.transferStops.map { index.stop(it)!!.name } }.toSet()
        assertTrue(transferNames.size >= 2, transferNames.toString())
    }

    @Test
    fun twoTransfersViaSaxeAndCharpennesIsProposed() {
        // Trajet réel de Roméo : D jusqu'à Saxe-Gambetta, B jusqu'à Charpennes, puis T1 ou T4.
        val plans = index.itineraries(stop("Parilly", "D"), stop("Croix-Luizet", "T1"))
        val lines = plans.map { p -> p.legs.joinToString(">") { it.line.shortName } }
        println(lines)
        assertTrue(lines.any { it == "D>B>T1" || it == "D>B>T4" }, lines.toString())
        // Les itinéraires sans bus passent avant ceux qui en prennent.
        val firstBus = plans.indexOfFirst { it.busLegs > 0 }
        assertTrue(firstBus == -1 || plans.drop(firstBus).all { it.busLegs > 0 }, lines.toString())
    }

    @Test
    fun variantsRoundTripAndReverse() {
        val plan = index.itineraries(stop("Parilly", "D"), stop("Croix-Luizet", "T1")).first()
        val variant = plan.toVariant()
        assertEquals(plan.signature, index.resolve(variant)!!.signature)
        val back = index.resolve(variant.reversed())!!
        assertEquals(plan.legs.map { it.line.id }.reversed(), back.legs.map { it.line.id })
    }

    @Test
    fun legacyTripWithSingleLineStillResolves() {
        val trip = Trip("t", "x", "fr-lyon-tcl", stop("Garibaldi", "D"), stop("Gare de Vénissieux", "D"), lineId = index.linesAt(stop("Garibaldi", "D")).first { it.shortName == "D" }.id, createdAt = 0.0)
        assertEquals("D", index.itinerariesOf(trip).single().legs.single().line.shortName)
    }
}
