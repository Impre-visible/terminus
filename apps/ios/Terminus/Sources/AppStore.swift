import Foundation
import Observation
import Shared

/// État de l'appli : réseau embarqué et données de l'utilisateur, stockées en local
/// dans Documents/terminus.json (format `AppData` du module Shared).
@MainActor
@Observable
final class AppStore {
    private(set) var data: AppData
    let network: Network?
    let index: NetworkIndex?

    @ObservationIgnored private let fileURL: URL

    init() {
        let url = URL.documentsDirectory.appendingPathComponent(AppData.companion.FILE_NAME)
        fileURL = url
        data = AppData.companion.fromJsonOrEmpty(text: try? String(contentsOf: url, encoding: .utf8))
        if let bundled = Bundle.main.url(forResource: "fr-lyon-tcl", withExtension: "json"),
           let json = try? String(contentsOf: bundled, encoding: .utf8) {
            let loaded = Network.companion.fromJson(text: json)
            network = loaded
            index = NetworkIndex(network: loaded)
        } else {
            network = nil
            index = nil
        }
        save(data.recordOpen())
    }

    /// Vrai une seule fois, quand l'appli a déjà servi (règle partagée avec Android).
    var shouldOfferDonation: Bool { DonationPolicy.shared.shouldOffer(data: data) }

    func markDonationOffered() { save(data.markDonationOffered()) }

    var trips: [Trip] { data.trips }
    var networkId: String { network?.id ?? "" }

    // MARK: - Écriture

    private func save(_ new: AppData) {
        data = new
        try? Data(new.toJson().utf8).write(to: fileURL, options: .atomic)
    }

    func upsert(_ trip: Trip) { save(data.upsert(trip: trip)) }

    func delete(_ trip: Trip) { save(data.remove(tripId: trip.id)) }

    func deleteAll() { save(AppData.companion.empty().withSettings(settings: data.settings)) }

    func update(_ trip: Trip, active: Bool? = nil, alertStopsBefore: Int? = nil, alertBeforeTransfer: Bool? = nil) {
        upsert(Trip(
            id: trip.id,
            name: trip.name,
            networkId: trip.networkId,
            stopA: trip.stopA,
            stopB: trip.stopB,
            lineId: trip.lineId,
            alertStopsBefore: Int32(alertStopsBefore ?? Int(trip.alertStopsBefore)),
            active: active ?? trip.active,
            createdAt: trip.createdAt,
            variants: trip.variants,
            alertBeforeTransfer: alertBeforeTransfer ?? trip.alertBeforeTransfer
        ))
    }

    func setOneShot(stopId: String?) {
        let alert = stopId.map {
            OneShotAlert(
                networkId: networkId,
                stopId: $0,
                alertStopsBefore: data.settings.defaultAlertStopsBefore,
                createdAt: Date().timeIntervalSince1970
            )
        }
        save(data.withOneShot(alert: alert))
    }

    func updateSettings(defaultAlertStopsBefore: Int? = nil, vibrate: Bool? = nil) {
        let s = data.settings
        save(data.withSettings(settings: UserSettings(
            networkId: s.networkId ?? network?.id,
            defaultAlertStopsBefore: Int32(defaultAlertStopsBefore ?? Int(s.defaultAlertStopsBefore)),
            vibrate: vibrate ?? s.vibrate
        )))
    }

    // MARK: - Lecture du réseau

    func stop(_ id: String) -> Stop? { index?.stop(id: id) }

    func stopName(_ id: String) -> String { stop(id)?.name ?? "Arrêt inconnu" }

    func line(_ id: String?) -> Line? { id.flatMap { index?.line(id: $0) } }

    func search(_ query: String) -> [Stop] { index?.searchStops(query: query, limit: 40) ?? [] }

    func lines(at stopId: String) -> [Line] { index?.linesAt(stopId: stopId) ?? [] }

    /// Itinéraires de `a` vers `b` : sans bus d'abord, puis le moins de correspondances (planificateur partagé).
    func itineraries(from a: String, to b: String) -> [Itinerary] {
        index?.itineraries(from: a, to: b, maxTransfers: 3, limit: 8) ?? []
    }

    /// Itinéraires enregistrés d'un trajet (variantes), dans le sens A vers B.
    func routes(for trip: Trip) -> [Itinerary] {
        guard let index else { return [] }
        return TripRoutes.shared.itineraries(index: index, trip: trip)
    }

    func route(for trip: Trip) -> Itinerary? { routes(for: trip).first }
}
