package dev.chevrier.terminus.shared.trips

import dev.chevrier.terminus.shared.network.Itinerary
import dev.chevrier.terminus.shared.network.NetworkIndex

/** Computed itinerary to a saveable variant. */
fun Itinerary.toVariant(): Variant = Variant(legs.map { LegRef(it.line.id, it.fromStop, it.toStop) })

/** Saved variant to an itinerary, or null if the network has changed. */
fun NetworkIndex.resolve(variant: Variant): Itinerary? {
    val legs = variant.legs.map { resolveLeg(it.lineId, it.from, it.to) ?: return null }
    return if (legs.isEmpty()) null else Itinerary(legs)
}

/** Itineraries of a trip in the A to B direction (or B to A if a line only runs that way). */
fun NetworkIndex.itinerariesOf(trip: Trip): List<Itinerary> =
    trip.effectiveVariants.mapNotNull { resolve(it) ?: resolve(it.reversed()) }

/** For Swift (extension functions are awkward there). */
object TripRoutes {
    fun variant(itinerary: Itinerary): Variant = itinerary.toVariant()
    fun resolve(index: NetworkIndex, variant: Variant): Itinerary? = index.resolve(variant)
    fun itineraries(index: NetworkIndex, trip: Trip): List<Itinerary> = index.itinerariesOf(trip)
}
