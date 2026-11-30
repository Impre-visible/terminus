package dev.chevrier.terminus.shared.trips

import dev.chevrier.terminus.shared.network.Itinerary
import dev.chevrier.terminus.shared.network.NetworkIndex

/** Itinéraire calculé vers variante enregistrable. */
fun Itinerary.toVariant(): Variant = Variant(legs.map { LegRef(it.line.id, it.fromStop, it.toStop) })

/** Variante enregistrée vers itinéraire, ou null si le réseau a changé. */
fun NetworkIndex.resolve(variant: Variant): Itinerary? {
    val legs = variant.legs.map { resolveLeg(it.lineId, it.from, it.to) ?: return null }
    return if (legs.isEmpty()) null else Itinerary(legs)
}

/** Itinéraires d'un trajet dans le sens A vers B (ou B vers A si une ligne ne va que dans ce sens). */
fun NetworkIndex.itinerariesOf(trip: Trip): List<Itinerary> =
    trip.effectiveVariants.mapNotNull { resolve(it) ?: resolve(it.reversed()) }

/** Pour Swift (les fonctions d'extension y sont peu pratiques). */
object TripRoutes {
    fun variant(itinerary: Itinerary): Variant = itinerary.toVariant()
    fun resolve(index: NetworkIndex, variant: Variant): Itinerary? = index.resolve(variant)
    fun itineraries(index: NetworkIndex, trip: Trip): List<Itinerary> = index.itinerariesOf(trip)
}
